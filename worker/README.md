# Shawty — Email Worker

Edge email queue service for **Shawty**, built with **Hono 5** on **Cloudflare Workers**, backed by **Cloudflare D1**, and delivered via **Resend**.

- **Live Worker:** [worker-shawty.leshgo.win](https://worker-shawty.leshgo.win)
- **API Docs:** [`/swagger-ui`](https://worker-shawty.leshgo.win/swagger-ui) · [`/openapi.json`](https://worker-shawty.leshgo.win/openapi.json)

---

## Features

- **D1-Backed Email Queue:** Enqueues transactional emails into `email_queue` (`202 Accepted`) so Spring Boot requests never block on third-party mail APIs.
- **One-by-One Cron Consumer (`* * * * *`):** Scheduled worker claims pending rows (`status = 'processing'`) and sends up to 10 emails sequentially per minute via Resend (up to 3 retry attempts).
- **Zod + OpenAPI 3.1:** Request/response schemas defined with `@hono/zod-openapi` and served at `/openapi.json` and read-only `/swagger-ui`.
- **Timing-Safe Auth & Escaped Templates:** Bearer `WORKER_API_SECRET` verified with constant-time comparison and HTML-escaped email templates.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Runtime | Cloudflare Workers (`cf` CLI + Vite) |
| Framework | Hono 5 + `@hono/zod-openapi` |
| Queue Storage | Cloudflare D1 (`EMAIL_QUEUE_DB`) |
| Mail Provider | Resend HTTP API |
| Language | TypeScript |

---

## Endpoints & Triggers

| Type | Target | Auth | Purpose |
| --- | --- | --- | --- |
| `GET` | `/` | Public | Status check (`{ status: "ok", service: "shawty-worker" }`) |
| `GET` | `/health` | Public | Health check (`{ status: "ok", service: "shawty-worker" }`) |
| `GET` | `/openapi.json` | Public | OpenAPI 3.1 JSON spec generated from Zod schemas |
| `GET` | `/swagger-ui` | Public | Read-only Swagger UI (`supportedSubmitMethods: []`) |
| `POST` | `/enqueue` | Bearer `WORKER_API_SECRET` | Validates payload, inserts into D1 `email_queue`, returns `202 Accepted` `{ status: "queued", id }` |
| Cron | `* * * * *` (`scheduled()`) | Internal | Drains pending D1 rows one-by-one via Resend (up to 10/run, max 3 attempts) |

### Supported `reason` Values

- `WELCOME` — Welcome email on new user registration
- `ENCOURAGE_FIRST_LINK` — Onboarding nudge for accounts with 0 links after 24 hours
- `LINKS_EXPIRING_SOON` — Digest of low-traffic owned links expiring within 12 hours
- `PASSWORD_RESET_OTP` — 6-digit OTP for forgot/reset password
- `DELETE_ACCOUNT_OTP` — 6-digit OTP for account deletion

---

## Project Structure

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
│   └── email.ts                 # EmailReason & Zod OpenAPI schemas
└── utils/
    └── security.ts              # Bearer extraction, timing-safe compare, HTML escaping
```

---

## Configuration & Secrets

Bindings (`EMAIL_QUEUE_DB`, `WORKER_API_SECRET`, `RESEND_API_KEY`, `EMAIL_FROM`) and the `* * * * *` cron trigger are declared in `cloudflare.config.ts`. Copy `.env.example` to `.env` (and `.dev.vars` for local `cf dev` — both gitignored):

```env
WORKER_API_SECRET=replace-with-shared-secret
RESEND_API_KEY=re_xxxxxxxxx
EMAIL_FROM=Shawty <noreply@shawty.leshgo.win>
```

> `ensureQueueSchema()` creates the `email_queue` table automatically on first run; `migrations/0001_email_queue.sql` is also included for explicit D1 provisioning.
