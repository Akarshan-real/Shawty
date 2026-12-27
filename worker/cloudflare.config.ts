import { bindings, defineConfig, triggers } from 'cf/config'
import * as entrypoint from './src/index.ts' with { type: 'cf-worker' }

export default defineConfig({
  worker: {
    name: 'worker',
    compatibilityDate: '2026-12-17',
    entrypoint,
    triggers: [triggers.scheduled({ schedule: '* * * * *' })],
    env: {
      EMAIL_QUEUE_DB: bindings.d1(),
      WORKER_API_SECRET: bindings.secret(),
      RESEND_API_KEY: bindings.secret(),
      EMAIL_FROM: bindings.text('Shawty <noreply@shawty.leshgo.win>')
    }
  }
})
