import { OpenAPIHono, createRoute } from '@hono/zod-openapi'
import { HealthResponseSchema } from '../types/email.ts'

export const healthRoutes = new OpenAPIHono<{ Bindings: Env }>()

const rootRoute = createRoute({
  method: 'get',
  path: '/',
  tags: ['Health'],
  summary: 'Worker status check',
  responses: {
    200: {
      description: 'Worker is running',
      content: {
        'application/json': {
          schema: HealthResponseSchema
        }
      }
    }
  }
})

const healthRoute = createRoute({
  method: 'get',
  path: '/health',
  tags: ['Health'],
  summary: 'Worker health check',
  responses: {
    200: {
      description: 'Worker is healthy',
      content: {
        'application/json': {
          schema: HealthResponseSchema
        }
      }
    }
  }
})

healthRoutes.openapi(rootRoute, (c) => {
  return c.json({ status: 'ok', service: 'shawty-worker' }, 200)
})

healthRoutes.openapi(healthRoute, (c) => {
  return c.json({ status: 'ok', service: 'shawty-worker' }, 200)
})
