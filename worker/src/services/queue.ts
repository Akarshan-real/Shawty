import { sendViaResend } from './resend.ts'
import { buildEmailContent } from '../templates/emailTemplates.ts'
import type { EnqueuePayload } from '../types/email.ts'

const MAX_ATTEMPTS = 3
const BATCH_SIZE = 10

interface QueueRow {
  id: string
  payload_json: string
  attempts: number
}

export async function ensureQueueSchema(db: D1Database): Promise<void> {
  await db
    .prepare(
      `CREATE TABLE IF NOT EXISTS email_queue (
        id TEXT PRIMARY KEY,
        email TEXT NOT NULL,
        username TEXT,
        reason TEXT NOT NULL,
        payload_json TEXT NOT NULL,
        status TEXT NOT NULL DEFAULT 'pending',
        attempts INTEGER NOT NULL DEFAULT 0,
        last_error TEXT,
        created_at TEXT NOT NULL,
        updated_at TEXT NOT NULL
      )`
    )
    .run()

  await db
    .prepare(
      `CREATE INDEX IF NOT EXISTS idx_email_queue_status_created
        ON email_queue (status, created_at)`
    )
    .run()
}

export async function enqueueEmail(db: D1Database, payload: EnqueuePayload): Promise<string> {
  await ensureQueueSchema(db)

  const id = crypto.randomUUID()
  const now = new Date().toISOString()

  await db
    .prepare(
      `INSERT INTO email_queue (id, email, username, reason, payload_json, status, attempts, created_at, updated_at)
       VALUES (?, ?, ?, ?, ?, 'pending', 0, ?, ?)`
    )
    .bind(
      id,
      payload.email,
      payload.username ?? null,
      payload.reason,
      JSON.stringify(payload),
      now,
      now
    )
    .run()

  return id
}

/**
 * Drains pending jobs from D1 strictly one-by-one.
 * Claiming each row with status='processing' prevents double sends if cron ticks overlap.
 */
export async function processEmailQueue(env: Env): Promise<void> {
  if (!env.RESEND_API_KEY) {
    console.warn('RESEND_API_KEY is not configured; skipping email queue run.')
    return
  }

  const db = env.EMAIL_QUEUE_DB
  await ensureQueueSchema(db)

  const { results } = await db
    .prepare(
      `SELECT id, payload_json, attempts
       FROM email_queue
       WHERE status = 'pending'
       ORDER BY created_at ASC
       LIMIT ?`
    )
    .bind(BATCH_SIZE)
    .all<QueueRow>()

  for (const row of results) {
    const now = new Date().toISOString()
    const claimed = await db
      .prepare(
        `UPDATE email_queue
         SET status = 'processing', updated_at = ?
         WHERE id = ? AND status = 'pending'`
      )
      .bind(now, row.id)
      .run()

    if (!claimed.meta.changes) {
      continue
    }

    let payload: EnqueuePayload
    try {
      payload = JSON.parse(row.payload_json) as EnqueuePayload
    } catch {
      await markFailed(db, row.id, row.attempts + 1, 'Invalid payload_json', true)
      continue
    }

    const { subject, text, html } = buildEmailContent(payload)
    const result = await sendViaResend({
      apiKey: env.RESEND_API_KEY,
      from: env.EMAIL_FROM || 'Shawty <noreply@shawty.leshgo.win>',
      to: payload.email,
      subject,
      text,
      html
    })

    if (result.ok) {
      await db
        .prepare(
          `UPDATE email_queue
           SET status = 'sent', last_error = NULL, updated_at = ?
           WHERE id = ?`
        )
        .bind(new Date().toISOString(), row.id)
        .run()
    } else {
      const nextAttempts = row.attempts + 1
      await markFailed(
        db,
        row.id,
        nextAttempts,
        `Resend HTTP ${result.status}`,
        nextAttempts >= MAX_ATTEMPTS
      )
    }
  }
}

async function markFailed(
  db: D1Database,
  id: string,
  attempts: number,
  error: string,
  permanent: boolean
): Promise<void> {
  const nextStatus = permanent ? 'failed' : 'pending'
  await db
    .prepare(
      `UPDATE email_queue
       SET status = ?, attempts = ?, last_error = ?, updated_at = ?
       WHERE id = ?`
    )
    .bind(nextStatus, attempts, error.slice(0, 300), new Date().toISOString(), id)
    .run()
}
