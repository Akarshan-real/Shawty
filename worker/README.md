# Shawty Email Worker

Hono 5 on Cloudflare Workers with a **free-tier D1-backed email queue** and **Cron Trigger (`* * * * *`)** that drains pending emails strictly **one-by-one** via **Resend**.

## Endpoints & Triggers

| Type | Target | Auth | Purpose |
|---|---|---|---|
| `GET` | `/` | Public | Status check (`{ status: "ok", service: "shawty-worker" }`) |
| `GET` | `/health` | Public | Health check (`{ status: "ok", service: "shawty-worker" }`) |
| `GET` | `/openapi.json` | Public | OpenAPI 3.1 JSON spec generated from Zod schemas |
| `GET` | `/swagger-ui` | Public | Read-only Swagger UI (`supportedSubmitMethods: []`) |
| `POST` | `/enqueue` | Bearer `WORKER_API_SECRET` | Validates payload, inserts into D1 `email_queue`, returns `202 Accepted` `{ status: "queued", id }` |
| Cron | `* * * * *` (`scheduled()`) | Internal | Claims pending rows from D1 (`status = 'processing'`) and sends up to 10 emails one-by-one via Resend (up to 3 attempts) |

Supported `reason` values: `WELCOME`, `ENCOURAGE_FIRST_LINK`, `LINKS_EXPIRING_SOON`, `PASSWORD_RESET_OTP`, `DELETE_ACCOUNT_OTP`.

## Structure

```text
migrations/
└── 0001_email_queue.sql         # D1 email_queue schema & index
src/
├── index.ts                     # Exports { fetch, scheduled }
├── routes/
│   ├── health.ts                # GET / and GET /health
│   └── enqueue.ts               # POST /enqueue -> 202 queued in D1
├── services/
│   ├── queue.ts                 # D1 enqueue + one-by-one cron consumer
│   └── resend.ts                # Resend HTTP API client
├── templates/
│   └── emailTemplates.ts        # Subject / text / HTML builders per reason
├── types/
│   └── email.ts                 # EmailReason & payload types
└── utils/
    └── security.ts              # Bearer extraction, timing-safe compare, HTML escaping
```

## Setup & Commands

Bindings (`EMAIL_QUEUE_DB`, `WORKER_API_SECRET`, `RESEND_API_KEY`, `EMAIL_FROM`) and the `* * * * *` cron trigger are declared in `cloudflare.config.ts`. Copy `.env.example` to `.env` (and `.dev.vars` for local `cf dev` secret bindings — both are gitignored):

```text
WORKER_API_SECRET=replace-with-shared-secret
RESEND_API_KEY=re_xxxxxxxxx
```

```bash
npm install
npm run typecheck   # regenerates .cloudflare/types and runs tsc
npm run build
npm run dev         # local Cloudflare dev via cf CLI (local D1 + Cron Explorer at /cdn-cgi/local/explorer)
npm run deploy
```

Note: The queue table is also created automatically on first run via `ensureQueueSchema()`, and `migrations/0001_email_queue.sql` is provided if you prefer applying migrations explicitly when provisioning a production D1 database.
