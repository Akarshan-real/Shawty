import { OpenAPIHono, createRoute } from '@hono/zod-openapi'
import { enqueueEmail } from '../services/queue.ts'
import {
  EnqueuePayloadSchema,
  ErrorResponseSchema,
  QueuedResponseSchema,
  VALID_REASONS,
  type EnqueuePayload
} from '../types/email.ts'
import { extractBearerToken, timingSafeEqual } from '../utils/security.ts'

export const enqueueRoutes = new OpenAPIHono<{ Bindings: Env }>()

const enqueueRoute = createRoute({
  method: 'post',
  path: '/enqueue',
  tags: ['Email Queue'],
  summary: 'Queue an email job in D1',
  description:
    'Validates the notification payload and stores it in Cloudflare D1. A cron trigger (* * * * *) drains queued jobs one-by-one via Resend.',
  security: [{ bearerAuth: [] }],
  request: {
    body: {
      required: true,
      content: {
        'application/json': {
          schema: EnqueuePayloadSchema
        }
      }
    }
  },
  responses: {
    202: {
      description: 'Email job queued',
      content: {
        'application/json': {
          schema: QueuedResponseSchema
        }
      }
    },
    400: {
      description: 'Invalid payload',
      content: {
        'application/json': {
          schema: ErrorResponseSchema
        }
      }
    },
    401: {
      description: 'Missing or invalid Bearer secret',
      content: {
        'application/json': {
          schema: ErrorResponseSchema
        }
      }
    },
    500: {
      description: 'Failed to enqueue job',
      content: {
        'application/json': {
          schema: ErrorResponseSchema
        }
      }
    },
    503: {
      description: 'WORKER_API_SECRET is not configured',
      content: {
        'application/json': {
          schema: ErrorResponseSchema
        }
      }
    }
  }
})

enqueueRoutes.openapi(enqueueRoute, async (c) => {
  const expectedSecret = c.env.WORKER_API_SECRET
  if (!expectedSecret) {
    return c.json({ error: 'Worker secret is not configured.' }, 503)
  }

  const token = extractBearerToken(c.req.header('Authorization'))
  if (!token || !timingSafeEqual(token, expectedSecret)) {
    return c.json({ error: 'Unauthorized.' }, 401)
  }

  let body: EnqueuePayload
  try {
    body = c.req.valid('json')
  } catch {
    return c.json({ error: 'Invalid JSON body.' }, 400)
  }

  if (!VALID_REASONS.has(body.reason)) {
    return c.json({ error: 'Invalid notification reason.' }, 400)
  }

  if (body.reason === 'LINKS_EXPIRING_SOON' && (!Array.isArray(body.links) || body.links.length === 0)) {
    return c.json({ error: 'links array is required for LINKS_EXPIRING_SOON.' }, 400)
  }

  if (
    (body.reason === 'PASSWORD_RESET_OTP' || body.reason === 'DELETE_ACCOUNT_OTP') &&
    (!body.otp || typeof body.otp !== 'string')
  ) {
    return c.json({ error: `otp is required for ${body.reason}.` }, 400)
  }

  try {
    const id = await enqueueEmail(c.env.EMAIL_QUEUE_DB, body)
    return c.json({ status: 'queued' as const, id }, 202)
  } catch (err) {
    console.error('Failed to enqueue email:', err)
    return c.json({ error: 'Failed to enqueue email.' }, 500)
  }
})
