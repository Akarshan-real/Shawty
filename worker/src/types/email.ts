import { z } from '@hono/zod-openapi'

export const EmailReasonSchema = z
  .enum([
    'WELCOME',
    'ENCOURAGE_FIRST_LINK',
    'LINKS_EXPIRING_SOON',
    'PASSWORD_RESET_OTP',
    'DELETE_ACCOUNT_OTP'
  ])
  .openapi('EmailReason')

export type EmailReason = z.infer<typeof EmailReasonSchema>

export const ExpiringLinkSchema = z
  .object({
    shortCode: z.string().min(1).openapi({ example: 'aB3x' }),
    shortUrl: z.string().url().openapi({ example: 'https://api-shawty.leshgo.win/aB3x' }),
    longUrl: z.string().url().openapi({ example: 'https://example.com/long/path' }),
    expiresAt: z.string().datetime().openapi({ example: '2026-12-28T12:00:00Z' })
  })
  .openapi('ExpiringLink')

export type ExpiringLink = z.infer<typeof ExpiringLinkSchema>

export const EnqueuePayloadSchema = z
  .object({
    email: z.string().email().openapi({ example: 'user@example.com' }),
    username: z.string().optional().openapi({ example: 'akarshan' }),
    reason: EmailReasonSchema,
    links: z.array(ExpiringLinkSchema).optional(),
    otp: z.string().optional().openapi({ example: '482910' }),
    expiresInMinutes: z.number().int().positive().optional().openapi({ example: 10 })
  })
  .openapi('EnqueuePayload')

export type EnqueuePayload = z.infer<typeof EnqueuePayloadSchema>

export const HealthResponseSchema = z
  .object({
    status: z.string().openapi({ example: 'ok' }),
    service: z.string().openapi({ example: 'shawty-worker' })
  })
  .openapi('HealthResponse')

export const QueuedResponseSchema = z
  .object({
    status: z.literal('queued'),
    id: z.string().uuid()
  })
  .openapi('QueuedResponse')

export const ErrorResponseSchema = z
  .object({
    error: z.string()
  })
  .openapi('ErrorResponse')

export const VALID_REASONS = new Set<EmailReason>(EmailReasonSchema.options)
