import { swaggerUI } from '@hono/swagger-ui'
import { OpenAPIHono } from '@hono/zod-openapi'
import { enqueueRoutes } from './routes/enqueue.ts'
import { healthRoutes } from './routes/health.ts'
import { processEmailQueue } from './services/queue.ts'

const app = new OpenAPIHono<{ Bindings: Env }>()

app.openAPIRegistry.registerComponent('securitySchemes', 'bearerAuth', {
  type: 'http',
  scheme: 'bearer',
  description: 'Shared WORKER_API_SECRET token used by the Spring Boot backend.'
})

app.route('/', healthRoutes)
app.route('/', enqueueRoutes)

app.doc31('/openapi.json', {
  openapi: '3.1.0',
  info: {
    title: 'Shawty Email Worker API',
    version: '1.0.0',
    description:
      'Cloudflare Hono worker with a free-tier D1-backed email queue drained one-by-one via Cron Trigger and Resend.'
  },
  servers: [{ url: '/', description: 'Current host' }]
})

app.get(
  '/swagger-ui',
  swaggerUI({
    url: '/openapi.json',
    supportedSubmitMethods: []
  })
)

export default {
  fetch: app.fetch,
  async scheduled(_controller: ScheduledController, env: Env, ctx: ExecutionContext) {
    ctx.waitUntil(processEmailQueue(env))
  }
}
