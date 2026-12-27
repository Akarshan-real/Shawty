# Shawty

**A modern URL shortener with safe URL validation, JWT auth, Redis caching, and self-healing link expiry.**

[![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.1-6DB33F?style=flat-square)](https://spring.io/projects/spring-boot)
[![Next.js](https://img.shields.io/badge/Next.js-16.5.3-black?style=flat-square)](https://nextjs.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=flat-square)](https://www.postgresql.org/)
[![Redis](https://img.shields.io/badge/Redis-DC382D?style=flat-square)](https://redis.io/)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue?style=flat-square)](LICENSE)

> **Project status:** Active development. The Spring Boot backend core (auth, role-based access control, profile/PFP & link deletion, email OTP password reset & account deletion, shortening, redirects, URL validation, Redis cache, background renewal, Redis-backed rate limiting, structured JSON logging, an admin log viewer API, and public read-only OpenAPI / Swagger docs) is implemented, compiles on JDK 21, and has an automated unit + integration test suite (`.\mvnw.cmd test`, 33 tests passing). It is wired for **Neon PostgreSQL** and **Upstash Redis** via `.env` / environment variables, database schema is managed by **Flyway migrations**, concurrent shortening of the same new URL is race-safe, and public health endpoints (`/api/health` via `PublicController`, plus Actuator `/actuator/health`) report both PostgreSQL and Redis status for uptime monitors such as UptimeRobot. It has been booted and smoke-tested end-to-end against a live Neon + Upstash setup. Remaining roadmap items (analytics, deployment infra) live in [`Target.md`](Target.md).

---

## What is Shawty?

Shawty turns long URLs into short, shareable links like `https://your-domain.com/aB3x`, then redirects visitors to the original destination.

You can shorten a URL anonymously, or create an account to keep your links tied to your profile. Every link is automatically checked before it is shortened, cached in both directions (long → short and short → long), and given a 7-day lifetime that can renew itself when a link is popular and its destination is still healthy.

The repository contains three apps:

| Part | Location | Stack | Status |
|---|---|---|---|
| **Backend API** | `src/` (root Maven project) | Java 21, Spring Boot 4.2.1, PostgreSQL, Redis, Spring Security + JWT | Core implemented, live-verified |
| **Frontend** | `frontend/` | Next.js 16.5.3, React 19.3.1, Tailwind 4, TypeScript | Core UI & JWT auth wired (home, login, signup, `/change-password`, `/profile/links`, `/profile/settings`, `/admin/logs`, `/terms`, `/privacy`, 404/error, `/api` proxy) |
| **Edge worker** | `worker/` | Hono 5 on Cloudflare Workers | Email worker v1 implemented (D1 queue + Cron consumer + Resend) |

---

## Features

- **Instant URL shortening** — `POST /api/links` for guests, `POST /api/me/links` for signed-in users.
- **One long URL → exactly one short URL, globally** — enforced by PostgreSQL unique constraints and a service-level lookup; concurrent submissions of the same new URL are race-safe (the losing request re-reads and returns the winner's link instead of failing).
- **4-character Base62 short codes** — `0-9`, `A-Z`, `a-z` (62⁴ = 14,776,336 possible codes), CSPRNG-generated with collision retries.
- **Safe URL validation** — only absolute `http`/`https` URLs, normalized before storage, reachability checked with `HEAD` (falling back to `GET`), and protected against SSRF on every redirect hop.
- **Optional accounts with JWT auth** — BCrypt password hashing, 5-minute access tokens, 7-day refresh tokens.
- **Role-based access control** — `USER` and `ADMIN` roles stored in PostgreSQL and carried in a JWT `role` claim; admin-only routes live under `/api/admin/**`. New accounts get `ADMIN` when their email matches `ADMIN_EMAILS` at registration; existing users can be promoted with SQL.
- **Structured JSON Lines logging** — rotating local files capped at 3 (`shawty.log`, `shawty.1.log`, `shawty.2.log`; 1 MB trigger, oldest deleted on rollover), request correlation IDs (`X-Request-Id` echoed), async MDC propagation, safe redaction of secrets/tokens/bodies/URLs, and throttled Redis fallback warnings.
- **Admin log viewer API** — `GET /api/admin/logs` (`ADMIN` only) returns parsed file metadata and lines; `GET /api/admin/logs/{fileName}` returns the raw log file as `text/plain` for display and custom client-side export (PDF, JSON, TXT, LOG) ahead of the future frontend logs page.
- **Optional CORS allowlist** — `CORS_ALLOWED_ORIGINS` (empty by default) optionally lets specific browser origins call `/api/**` directly; leave it empty when the frontend proxies `/api/*` from its own origin.
- **Redis-backed rate limiting** — atomic Lua fixed-window limits across shorten, auth, refresh, redirect, and admin endpoints, with configurable client-IP header (`CF-Connecting-IP` / `X-Forwarded-For`), standard `X-RateLimit-*` + `Retry-After` headers, and fail-open degradation when Redis is unavailable.
- **Public read-only API docs** — Swagger UI at `/swagger-ui.html` (with "Try it out" disabled) and OpenAPI 3.1 JSON/YAML at `/v3/api-docs` and `/v3/api-docs.yaml`, plus exported [`docs/openapi.yaml`](docs/openapi.yaml).
- **Email notifications (`worker/`):** Hono worker on Cloudflare Workers (`POST /enqueue` protected by `WORKER_API_SECRET`) queues jobs in **Cloudflare D1** (`202 Accepted`) and drains them one-by-one every minute via a Cron Trigger using **Resend** for `WELCOME` (on registration), `ENCOURAGE_FIRST_LINK` (after 24 hours with 0 links), `LINKS_EXPIRING_SOON` (links expiring within 12 hours with `hits <= 5`), `PASSWORD_RESET_OTP` (forgot-password OTP), and `DELETE_ACCOUNT_OTP` (account deletion OTP); owners can also re-submit their own link within 12 hours of expiry to reset its 7-day lifetime.
- **Two-way Redis cache** — `longUrl → link` and `shortCode → link` snapshots with a 1-hour TTL, so both shortening and redirects can skip PostgreSQL.
- **Self-healing link lifecycle** — links live 7 days in PostgreSQL; near cache expiry a background job re-verifies the destination and renews hot, healthy links; dead destinations expire to `410 Gone`.
- **Graceful degradation** — if Redis is unavailable, the app logs the failure (throttled) and falls back to PostgreSQL.
- **Health checks for uptime monitors** — public `/api/health` endpoints in `PublicController` (backed by the same Actuator health indicators as `/actuator/health`) report both PostgreSQL (`db`) and Redis (`redis`) component statuses, plus liveness/readiness probes, ready for UptimeRobot.
- **Consistent JSON errors** — every API error uses the same `{ timestamp, status, error, message }` shape; stack traces are never exposed in responses.

---

## Architecture

```mermaid
flowchart LR
    Client["Browser / API client"] -->|"REST /api/* + JWT"| FE["Frontend<br/>Next.js 16 · React 19"]
    Client -->|"GET /{code}"| API
    FE -->|JSON API| API

    subgraph Backend["Shawty backend"]
        API["Spring Boot API<br/>Java 21 · Spring Boot 4.2.1"]
    end

    API <-->|"cache-aside · 1h TTL · hits · locks"| Redis[("Redis")]
    API <-->|"JPA / Hibernate"| PG[("PostgreSQL")]
    API -->|"HEAD / GET · SSRF-safe checks"| Target["Destination websites"]
    API -.->|"enqueue email (planned)"| Worker["Cloudflare Worker<br/>Hono 5 · email queue"]
```

**Request flow at a glance**

- **Shortening:** validate + verify URL → check Redis by long URL → on miss read/write PostgreSQL → cache both `longUrl` and `shortCode` keys.
- **Redirecting:** look up `shortCode` in Redis → on miss read PostgreSQL and re-cache → `302 Found` to the long URL.

---

## Tech Stack

### Backend (`src/`)
- **Java 21** (Eclipse Adoptium / Temurin) · **Spring Boot 4.2.1** · Maven Wrapper
- **Spring Web MVC** (with async `CompletableFuture` endpoints), **Spring Data JPA / Hibernate** (schema validation only), **Flyway** migrations, **PostgreSQL** (managed with **Neon**)
- **Spring Data Redis** (JSON snapshots via Jackson 3; managed with **Upstash**, TLS via `rediss://`), **Spring Security** OAuth2 resource server with Nimbus JWT (HS256) and role-based `JwtAuthenticationConverter`
- **Structured logging** — Logback with Spring Boot's `StructuredLogEncoder` (`logstash` JSON Lines format) for files and a readable console pattern with MDC request/user IDs
- **API docs** — `springdoc-openapi-starter-webmvc-ui` 3.3.1 (read-only Swagger UI + OpenAPI 3.1 spec)
- **Bean Validation** (Jakarta Validation), **Lombok**

### Frontend (`frontend/`)
- **Next.js 16.5.3**, **React 19.3.1**, **Tailwind CSS 4.3.3**, **TypeScript**
- React Hook Form, Zod, Zustand

### Worker (`worker/`)
- **Hono 5** on **Cloudflare Workers**, Vite + `@cloudflare/vite-plugin` + `cf` CLI
- Planned role: receive one HTTP call from the backend and send queued emails (e.g. "your link is here, it expires in X days")

---

## Repository Layout

```text
shawty/
├── src/                              # Spring Boot backend
│   └── main/java/io/github/akarshanreal/shawty/
│       ├── cache/                    # CachedLink snapshot + LinkCacheService (Redis)
│       ├── config/                   # SecurityConfig, JwtProperties, AsyncConfig, LoggingConfig, RateLimit*, WebMvcConfig, OpenApiConfig
│       ├── controllers/              # User, Auth, Link, Redirect, Public, AdminLog, GlobalExceptionHandler
│       ├── dtos/                     # Request / response records (incl. LogFileResponse)
│       ├── enums/                    # Shared enums (TokenType, NormalizeType, UrlCheckMethod, Role)
│       ├── exceptions/               # Domain exceptions (incl. RateLimitExceededException)
│       ├── logging/                  # LogContext, RequestIdFilter, RequestLoggingFilter
│       ├── models/                   # JPA entities: User, Link
│       ├── repositories/             # Spring Data JPA repositories
│       └── services/                 # UserService, JwtService, LinkService, LinkRefreshService, UrlValidator, LogFileService, RateLimitService
│   └── resources/
│       ├── application.yaml          # Env-driven config (Neon, Upstash, JWT, Flyway, logging, rate-limit, springdoc, admin emails)
│       ├── logback-spring.xml        # Console pattern + JSON Lines 3-file rotating appender
│       └── db/migration/             # Flyway versioned SQL migrations (V1__init.sql, V2__add_user_role.sql)
├── docs/openapi.yaml                 # Exported OpenAPI 3.1 specification
├── frontend/                         # Next.js 16 frontend (home, login, signup, Zustand + Axios JWT refresh, /api proxy)
├── worker/                           # Cloudflare Worker / Hono (future email queue)
├── AGENTS.md                         # Internal source of truth + agent protocols
├── Target.md                         # Future scalability & infrastructure roadmap
├── compose.yaml / Dockerfile         # Local Docker Compose (Postgres, Redis, API) & multi-stage backend image
└── pom.xml                           # Maven build (Spring Boot 4.2.1, Java 21)
```

---

## How It Works

### 1. Shortening a URL

1. The raw URL is trimmed and parsed. It must be 4–2000 characters and an absolute `http`/`https` URL with a host.
2. It is normalized: lowercase scheme/host, default port removed, dot segments resolved, empty path turned into `/`, query and fragment preserved.
3. **SSRF protection:** the host is resolved and rejected if it is `localhost` or resolves to a private, loopback, link-local, CGNAT, multicast, or documentation address. Every redirect hop is re-checked.
4. **Reachability check:** an async `HEAD` request (falling back to `GET` if `HEAD` is rejected) follows up to 5 redirects with a 5-second connect timeout and 10-second request timeout. The final status must be `2xx`, otherwise the request fails with `400` and a specific message.
5. Redis is checked under `link:long:{sha256(longUrl)}`. A valid hit increments the hit counter and returns immediately.
6. On a cache miss, PostgreSQL is checked by `long_url`:
   - **Existing link:** reused (same short code). If it had expired, it is reactivated with a fresh 7-day lifetime.
   - **New link:** a random 4-character Base62 code is generated (retried up to 10 times on collision) and saved with `expiresAt = now + 7 days`.
7. The link snapshot is cached under both `link:long:{sha256(longUrl)}` and `link:code:{shortCode}`, with TTL `min(1 hour, time remaining until expiresAt)`.

### 2. Redirecting a Short Link

`GET /{shortCode}` matches codes of the form `[0-9A-Za-z]{4}`.

1. Look up `link:code:{shortCode}` in Redis.
   - Found and not expired → `302 Found` with `Location: <longUrl>`.
   - Found but expired → evict and return `410 Gone`.
2. Cache miss → look up in PostgreSQL.
   - Missing → `404 Not Found`.
   - Expired → `410 Gone`.
   - Valid → cache the snapshot and respond `302 Found`.

### 3. Link Lifecycle & Background Renewal

| Setting | Value |
|---|---|
| Link lifetime in PostgreSQL | 7 days from creation |
| Redis cache TTL | 1 hour (capped by remaining link lifetime) |
| Hit counter TTL | 24 hours |
| Near-expiry refresh threshold | Redis TTL < 5 minutes |
| Hot-link threshold | More than 5 cache hits (`hits > 5`) |
| Renewal window | DB expiry is within the next 12 hours |
| Refresh lock | `lock:refresh:{shortCode}`, 2 minutes |

- Every cache hit increments `link:hits:{shortCode}` (shared by shortening and redirect hits).
- When a cached entry has **less than 5 minutes** of TTL left, the current request is still served from cache immediately, and **one** background refresh is started (guarded by a Redis `SET NX` lock so concurrent requests do not stampede).
- The background job re-verifies the destination with `GET` (redirects and SSRF checks included; healthy means final status `< 500`):
  - **Unhealthy** (5xx, unreachable, timeout, blocked) → set DB `expiresAt = now`, evict both cache keys. Later requests get `410 Gone`.
  - **Healthy and hot** (`hits > 5`) **and** DB expiry is under 12 hours away → reset DB `expiresAt = now + 7 days` (reset, not added), then re-cache.
  - **Healthy otherwise** → refresh only the cache (new 1-hour TTL, capped by DB expiry).
- Because the current request returns before the background check finishes, the first visitor near expiry may receive a link that is about to be marked dead; subsequent visitors are protected.
- New links and reactivated links start with `expiresAt = now + 7 days`.

### 4. URL Validation Rules

| Rule | Value |
|---|---|
| Allowed schemes | `http`, `https` |
| Length | 4–2000 characters |
| Redirects followed | Up to 5 (manual, each hop SSRF-checked) |
| Timeouts | 5 s connect · 10 s request |
| Shortening health requirement | Final status `200–299` (HEAD, GET fallback) |
| Renewal health requirement | Final status `< 500` (GET) |
| Blocked hosts | `localhost`, `*.localhost`, and any host resolving to private/loopback/link-local/CGNAT/multicast/documentation ranges |

### 5. Authentication & Security

- Passwords are stored as **BCrypt** hashes (never returned or logged).
- **JWT (HS256)**, issuer `shawty`, claims: `sub` (user id), `username`, `email`, `role`, `token_type`, `jti`, `iat`, `exp`.
  - **Access token:** 5 minutes, `token_type=access`.
  - **Refresh token:** 7 days, `token_type=refresh`.
- Access and refresh tokens use separate validators; a refresh token cannot be used on protected endpoints.
- Protected endpoints expect `Authorization: Bearer <accessToken>`. Missing/invalid/expired tokens return `401`; insufficient permission returns `403`; both use the standard `ApiError` JSON shape. Stack traces are never returned to clients (`server.error.include-stacktrace: never`).
- Users are resolved from token claims in the order **id → email → username**.
- **Roles:**
  - Every user has a `role` of `USER` (default) or `ADMIN`, stored in `users.role` (Flyway `V2__add_user_role.sql`, check constraint `ck_users_role`) and returned in `UserResponse` / `AuthResponse.user`.
  - The `role` claim in the access token is mapped to a single `ROLE_USER` or `ROLE_ADMIN` authority (missing/unknown defaults to `ROLE_USER`). `/api/admin/**` requires `ADMIN`.
  - At registration only, if the normalized email matches `ADMIN_EMAILS` (comma-separated, case-insensitive), the account is created as `ADMIN`. Existing accounts are never modified by config changes.
  - To promote/demote an existing user manually: `UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';` (or `'USER'`). A user's role is refreshed on `/api/auth/refresh`; an existing access token keeps its role claim until its 5-minute expiry.
- Refresh tokens are currently stateless: rotating issues a new pair, but old refresh tokens stay valid until their 7-day expiry. Revocation/logout is on the roadmap.

### 6. Logging & Observability

- **Output:** local files in `LOG_DIR` (default `logs/`, gitignored) are **JSON Lines** written by Spring Boot's `StructuredLogEncoder` (`logstash` format). Console output uses a readable pattern with `[req:<requestId>] [user:<userId>]`.
- **Rotation:** at most **3 files** — `shawty.log` (active) plus `shawty.1.log` and `shawty.2.log`. `LOG_MAX_FILE_SIZE` (default `1MB`) triggers rotation; the oldest file is deleted when rolling. Because Logback checks the size trigger every 100 ms, very high-throughput bursts may slightly exceed the limit before rolling.
- **Correlation:** each request gets a `requestId` — an incoming `X-Request-Id` validated as `[A-Za-z0-9._-]{1,64}`, or a generated UUID otherwise — echoed on the response and stored in MDC across async dispatches (`CompletableFuture`) and `@Async` background refresh tasks. `userId` is added once the user is resolved.
- **Redaction:** passwords, JWTs, `Authorization` headers, JWT/DB/Redis secrets and URLs, request/response bodies, query strings, and raw long URLs are never logged; events log short codes, IDs, roles, hosts, and HTTP statuses/paths only.
- **Access log:** one INFO line per completed request (`event=http_request method=... path=... status=... durationMs=... userId=...`). Successful health checks (`/api/health*`, `/actuator/health*`) and admin log reads (`/api/admin/logs*`) are skipped so monitoring and log polling do not feed back into the logs. Failed health checks are still logged.
- **Redis failure warnings:** throttled to one WARN per operation type per 60 seconds (repeats logged at DEBUG).
- **Admin log viewer:** `GET /api/admin/logs` reads the fixed log filenames only (no user-supplied paths) and returns the last `limit` lines of each existing file, newest file first. Reads are limited to 1–5000 lines per file (default 1000). `GET /api/admin/logs/{fileName}` returns a single file's raw content as `text/plain;charset=UTF-8` (`Content-Disposition: inline`, `Last-Modified`) so the frontend can display it and export it in whatever format it chooses (PDF/JSON/TXT/LOG).
- **CORS (optional):** controlled by `CORS_ALLOWED_ORIGINS` — comma-separated exact origins or wildcard patterns (e.g. `http://localhost:3000,https://shawty.example.com,https://*.vercel.app`), empty by default. When configured, `/api/**` accepts cross-origin browser requests from matching origins with methods `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`; allowed request headers are `Authorization`, `Content-Type`, `X-Request-Id`, and `Accept`; exposed response headers are `X-Request-Id`, `Content-Disposition`, `Last-Modified`, `Retry-After`, `X-RateLimit-Limit`, `X-RateLimit-Remaining`, and `X-RateLimit-Reset`; credentials are disabled (Bearer tokens, not cookies) and preflight results are cached for 3600 s. Allowed responses (including `401`/`403`/`404`/`429`) echo `Access-Control-Allow-Origin`; an `Origin` not matching the list gets `403` with no CORS headers. When empty, no `Access-Control-*` headers are added and cross-origin browser calls must go through a same-origin rewrite/proxy instead. CORS applies only to `/api/**` (not `/actuator/health*` or root redirects), is browser-enforced only, and is not authentication or rate limiting.

### 7. Rate Limiting

- **Mechanism:** atomic fixed-window Lua script in Redis (`rl:{policy}:{sha256(subject)}`), checked after Spring Security resolves any JWT principal so authenticated endpoints key by `userId` and public endpoints key by client IP.
- **Client IP header:** set `RATE_LIMIT_CLIENT_IP_HEADER` (e.g. `CF-Connecting-IP` behind Cloudflare or `X-Forwarded-For` behind Render; left-most IP is extracted). When unset/missing, `request.getRemoteAddr()` is used.
- **Fail-open on Redis outage:** if Redis is unreachable or times out, rate limiting emits a throttled `WARN` (`event=rate_limit_redis_fallback`, at most once per policy per 60 s) and allows the request through without `429`.
- **Headers & `429` responses:** allowed requests (when Redis responds) include `X-RateLimit-Limit`, `X-RateLimit-Remaining`, and `X-RateLimit-Reset` (epoch seconds). Exceeded limits return `429 Too Many Requests` in standard `ApiError` JSON with `Retry-After` (seconds) and `X-RateLimit-*` headers.
- **Default policies** *(all configurable via `app.rate-limit.policies.*` / `RATE_LIMIT_*` env vars)*:

| Endpoint | Scope | Default Limit |
|---|---|---|
| `POST /api/links` | Client IP | 20 req / 1 min |
| `POST /api/me/links` | Authenticated `userId` | 60 req / 1 min |
| `GET /api/me/links` | Authenticated `userId` | 120 req / 1 min |
| `POST /api/users/register` | Client IP | 5 req / 15 min |
| `POST /api/users/login` | Client IP **and** normalized account | 10 req / 15 min each |
| `POST /api/auth/refresh` | Client IP | 20 req / 15 min |
| `GET /{shortCode}` | Client IP | 300 req / 1 min |
| `GET /api/admin/**` | Authenticated `userId` | 60 req / 1 min |
| `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`, `POST /api/me/delete-otp`, `DELETE /api/me` | Client IP (auth) / `userId` (`/api/me*`) | 5 req / 15 min (+ 60 s OTP resend cooldown) |
| `/api/health*`, `/actuator/health*`, `/swagger-ui*`, `/v3/api-docs*` | Excluded | Unlimited |

---

## API Reference

Base URL in local development: `http://localhost:8080`.

**CORS:** direct browser calls from a different origin need that origin listed in `CORS_ALLOWED_ORIGINS` (for example `http://localhost:3000` or `https://shawty.example.com`). Same-origin proxy setups (e.g. Next.js rewriting `/api/*` to the backend) need no CORS entry. CORS applies to `/api/**` only; it is browser-enforced and does not replace authentication or rate limiting.

### Users & Auth

| Method | Endpoint | Auth | Body | Success |
|---|---|---|---|---|
| `POST` | `/api/users/register` | Public | `{ username, email, password }` | `201 Created` + `AuthResponse` (default `pfp: "luffy"`; sets `Location: /api/users/{id}`) |
| `POST` | `/api/users/login` | Public | `{ usernameOrEmail, password }` | `200 OK` + `AuthResponse` |
| `POST` | `/api/auth/refresh` | Public | `{ refreshToken }` | `200 OK` + `AuthResponse` (new token pair) |
| `GET` | `/api/users/{id}` | Bearer access token | — | `200 OK` + `UserResponse` (self only, otherwise `403`) |
| `GET` | `/api/me` | Bearer access token | — | `200 OK` + `UserResponse` |
| `PATCH` | `/api/me` | Bearer access token | `{ username?, email?, pfp? }` | `200 OK` + `AuthResponse` (updated user + refreshed tokens) |
| `PUT` | `/api/me/password` | Bearer access token | `{ currentPassword, newPassword }` | `204 No Content` |
| `POST` | `/api/auth/forgot-password` | Public | `{ email }` | `202 Accepted` + `OtpSentResponse` (anti-enumeration; queues `PASSWORD_RESET_OTP`) |
| `POST` | `/api/auth/reset-password` | Public | `{ email, otp, newPassword }` | `204 No Content` (single-use 6-digit OTP; resets password hash) |
| `POST` | `/api/me/delete-otp` | Bearer access token | — | `202 Accepted` + `OtpSentResponse` (queues `DELETE_ACCOUNT_OTP`) |
| `DELETE` | `/api/me` | Bearer access token | `{ otp }` | `204 No Content` (verifies OTP, sets owned links `user_id = NULL`, evicts Redis cache, deletes user) |

**Register validation:** username 4–64 characters, valid email (max 255), password 6–16 characters. Emails are normalized to trimmed lowercase; usernames are trimmed. `pfp` defaults to `"luffy"` and accepts the 21 character icon keys matching `frontend/public/pfps/*.webp`.

**`AuthResponse`**

```json
{
  "accessToken": "<jwt>",
  "refreshToken": "<jwt>",
  "tokenType": "Bearer",
  "expiresIn": 300,
  "refreshExpiresIn": 604800,
  "user": { "id": 1, "username": "akarshan", "email": "akarshan@example.com", "role": "USER", "pfp": "luffy" }
}
```

### Links

| Method | Endpoint | Auth | Body | Success |
|---|---|---|---|---|
| `POST` | `/api/links` | Public (guest) | `{ longUrl }` | `201 Created` + `LinkResponse` (`userId: null`) |
| `POST` | `/api/me/links` | Bearer access token | `{ longUrl }` | `201 Created` + `LinkResponse` (`userId` set) |
| `GET` | `/api/me/links` | Bearer access token | — | `200 OK` + `LinkResponse[]`, newest first |
| `DELETE` | `/api/me/links/{shortCode}` | Bearer access token | — | `204 No Content` (owner only; evicts Redis cache) |
| `GET` | `/{shortCode}` | Public | — | `302 Found` with `Location: <longUrl>` |

**`LinkResponse`**

```json
{
  "id": 42,
  "shortCode": "aB3x",
  "shortUrl": "http://localhost:8080/aB3x",
  "longUrl": "https://example.com/some/long/path?ref=shawty",
  "userId": null,
  "createdAt": "2026-12-26T10:15:30Z",
  "expiresAt": "2027-01-02T10:15:30Z"
}
```

`shortUrl` is built from the current request origin, while `shortCode` is the 4-character code stored in the database.

### Admin

Admin endpoints require an access token with `role=ADMIN` (`ROLE_ADMIN`). A `USER` token gets `403`; missing/invalid tokens get `401`.

| Method | Endpoint | Auth | Query | Success |
|---|---|---|---|---|
| `GET` | `/api/admin/logs` | Bearer access token with `ADMIN` role | `limit` (optional, default `1000`, clamped `1–5000`) | `200 OK` + `LogFileResponse[]` |
| `GET` | `/api/admin/logs/{fileName}` | Bearer access token with `ADMIN` role | — | `200 OK` + raw log file body (`text/plain;charset=UTF-8`) |

`GET /api/admin/logs` returns the raw JSON Lines of the local rotating log files in newest-first order: `shawty.log`, `shawty.1.log`, `shawty.2.log`. Each file's last `limit` lines are returned (a missing or unreadable file returns `exists: false` with empty `lines`). The endpoint reads fixed filenames only and is excluded from access logging.

```json
[
  {
    "name": "shawty.log",
    "exists": true,
    "size": 48213,
    "lastModified": "2026-12-27T09:30:11.512Z",
    "lines": [
      "{\"@timestamp\":\"2026-12-27T09:30:11.510Z\",\"level\":\"INFO\",\"message\":\"event=http_request method=GET path=/aB3x status=302 durationMs=2 userId=-\",\"requestId\":\"...\",\"userId\":\"\"}"
    ]
  },
  { "name": "shawty.1.log", "exists": true, "size": 1048576, "lastModified": "2026-12-27T08:10:00.000Z", "lines": ["..."] },
  { "name": "shawty.2.log", "exists": false, "size": 0, "lastModified": null, "lines": [] }
]
```

`GET /api/admin/logs/{fileName}` returns the exact raw file content without JSON wrapping, with headers useful for display/download:

```http
HTTP/1.1 200 OK
Content-Type: text/plain;charset=UTF-8
Content-Disposition: inline; filename="shawty.log"; filename*=UTF-8''shawty.log
Last-Modified: Sun, 27 Dec 2026 09:30:11 GMT

{"@timestamp":"2026-12-27T09:30:11.510Z","level":"INFO","message":"event=http_request method=GET path=/aB3x status=302 durationMs=2 userId=-","requestId":"...","userId":""}
...
```

- Allowed `fileName` values are only `shawty.log`, `shawty.1.log`, `shawty.2.log`; any other name or a missing/unreadable file returns `404` `ApiError` (`"Log file not found."`).
- The endpoint is protected by `ROLE_ADMIN` (`401` without a valid token, `403` for a `USER` token) and is excluded from access logging. The frontend can display the text as-is and convert/download it as JSON, TXT, `.log`, or PDF in the browser.

### Health

| Method | Endpoint | Auth | Success | Failure |
|---|---|---|---|---|
| `GET` | `/api/health` | Public | `200 OK` when overall status is `UP` | `503 Service Unavailable` when overall status is `DOWN` |
| `GET` | `/api/health/liveness` | Public | `200 OK` + `{"status":"UP"}` | `503` if liveness is `DOWN` |
| `GET` | `/api/health/readiness` | Public | `200 OK` + `{"status":"UP"}` | `503` if readiness is `DOWN` |
| `GET` | `/actuator/health` | Public | `200 OK` when overall status is `UP` | `503 Service Unavailable` when overall status is `DOWN` |
| `GET` | `/actuator/health/liveness` | Public | `200 OK` + `{"status":"UP"}` | `503` if liveness is `DOWN` |
| `GET` | `/actuator/health/readiness` | Public | `200 OK` + `{"status":"UP"}` | `503` if readiness is `DOWN` |

`PublicController` exposes `/api/health`, `/api/health/liveness`, and `/api/health/readiness` (content type `application/json`) and delegates to Spring Boot Actuator's `HealthEndpointWebExtension`, so the JSON body and HTTP status are identical to `/actuator/health*` (content type `application/vnd.spring-boot.actuator.v3+json`). Both path sets are public and always enabled.

`GET /api/health` (and `/actuator/health`) checks **both** PostgreSQL (`db`) and Redis (`redis`), plus built-in indicators (`diskSpace`, `ping`, `ssl`, `livenessState`, `readinessState`). Only component statuses are shown — no connection strings, hosts, or credentials:

```json
{
  "status": "UP",
  "components": {
    "db": { "status": "UP" },
    "diskSpace": { "status": "UP" },
    "livenessState": { "status": "UP" },
    "ping": { "status": "UP" },
    "readinessState": { "status": "UP" },
    "redis": { "status": "UP" },
    "ssl": { "status": "UP" }
  },
  "groups": ["liveness", "readiness"]
}
```

Because both `db` and `redis` are included, the overall status is `DOWN` (HTTP `503`) when either PostgreSQL or Redis is unreachable. Link shortening/redirects still fall back to PostgreSQL when Redis is down, so a Redis outage will make `/api/health` and `/actuator/health` report `DOWN` even though the API keeps serving requests.

### API Documentation (Read-Only Swagger UI & OpenAPI)

| Endpoint | Auth | Purpose |
|---|---|---|
| `GET /swagger-ui.html` (serves `/swagger-ui/index.html`) | Public | Interactive documentation UI with **"Try it out" disabled** (`supported-submit-methods: []`) |
| `GET /v3/api-docs` | Public | Live OpenAPI 3.1 JSON specification |
| `GET /v3/api-docs.yaml` | Public | Live OpenAPI 3.1 YAML specification |
| [`docs/openapi.yaml`](docs/openapi.yaml) | Repo file | Static exported OpenAPI 3.1 spec for client generation and offline review |

### Error Format

All errors return:

```json
{
  "timestamp": "2026-12-26T10:16:02Z",
  "status": 400,
  "error": "Bad Request",
  "message": "URL returned HTTP 404."
}
```

| Status | When |
|---|---|
| `400` | Invalid JSON/params, validation failure, invalid/unreachable/blocked URL |
| `401` | Wrong credentials, missing/invalid/expired access token, invalid refresh token |
| `403` | Accessing another user's profile, insufficient permission (e.g. non-admin on `/api/admin/**`) |
| `404` | Short code, user, log file, or route not found |
| `405` | HTTP method not allowed on the route |
| `409` | Username or email already registered |
| `410` | Link expired (or destination marked unhealthy) |
| `429` | Rate limit exceeded (`Retry-After` and `X-RateLimit-*` headers included) |
| `500` | Unexpected server error (details logged server-side; stack traces never returned) |
| `503` | Async request timed out (`"Request timed out."`), or health check reports `DOWN` |

---

## Configuration

`src/main/resources/application.yaml`:

| Env var | Default (local dev) | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/shawty` | JDBC URL for PostgreSQL / **Neon** |
| `DB_USERNAME` | `shawty` | PostgreSQL username |
| `DB_PASSWORD` | `shawty` | PostgreSQL password |
| `DB_SCHEMA` | `public` | PostgreSQL schema used by Flyway migrations and Hibernate validation (`spring.flyway.schemas` + `spring.jpa.properties.hibernate.default_schema`). Set to a schema your role owns if it lacks `CREATE` on `public`. |
| `REDIS_URL` | `redis://localhost:6379` | Redis connection URL; for **Upstash** use the `rediss://` URL (TLS) |
| `JWT_SECRET` | dev-only fallback in `application.yaml` | HMAC signing secret; **must be at least 32 UTF-8 bytes**. Always override in production. |
| `ADMIN_EMAILS` | empty (all registrations `USER`) | Comma-separated emails that register with `ADMIN` role (normalized lowercase at registration only) |
| `CORS_ALLOWED_ORIGINS` | empty (no CORS headers) | Optional comma-separated browser origins or wildcard patterns allowed to call `/api/**` directly (e.g. `http://localhost:3000,https://shawty.example.com`); leave empty when using same-origin proxy/rewrite setup. Avoid `*` in production. |
| `LOG_DIR` | `logs` | Directory for JSON Lines log files (`shawty.log`, `shawty.1.log`, `shawty.2.log`); created automatically, gitignored |
| `LOG_MAX_FILE_SIZE` | `1MB` | Logback size rotation trigger (e.g. `1MB`, `512KB`); oldest file deleted when rolling over |
| `RATE_LIMIT_ENABLED` | `true` | Enables/disables Redis-backed rate limiting |
| `RATE_LIMIT_CLIENT_IP_HEADER` | empty (`remoteAddr`) | Header containing the real client IP behind a proxy (`CF-Connecting-IP` for Cloudflare, `X-Forwarded-For` for Render) |
| `WORKER_URL` | empty (disabled) | Base URL of the Cloudflare Hono email worker (e.g. `https://worker-shawty.leshgo.win`) |
| `WORKER_API_SECRET` | empty | Shared Bearer secret for `POST /enqueue` on the email worker |
| `PUBLIC_BASE_URL` | `https://api-shawty.leshgo.win` | Base URL used by background notification emails when building `shortUrl` |

**Using `.env` (recommended for local development)**
- `application.yaml` imports an optional `.env` file from the repo root: `spring.config.import: optional:file:./.env[.properties]`.
- Copy the template and fill in your values:
  ```powershell
  Copy-Item .env.example .env
  ```
- `.env` is gitignored. Use plain `KEY=value` lines — no quotes, no `export`, no spaces around `=`, no inline comments after values, and avoid backslashes (Spring parses it as a `.properties` file).
- Real OS environment variables take precedence over `.env`. Run the app from the repo root so the relative path resolves.

**Neon setup notes**
- Neon gives a `postgresql://user:password@host/db?sslmode=require` string. For JDBC, change the prefix to `jdbc:postgresql://`, keep `?sslmode=require`, and pass the username/password via `DB_USERNAME` and `DB_PASSWORD` instead of embedding them in the URL:
  ```text
  DB_URL=jdbc:postgresql://ep-xxxx.region.aws.neon.tech/neondb?sslmode=require
  ```
- The direct (non-`-pooler`) endpoint is recommended because HikariCP already pools connections (max pool size 10, min idle 2, 30 s connection timeout). The database schema is created and versioned by Flyway on startup (`spring.flyway`); Hibernate only validates entities against the existing tables (`ddl-auto: validate`).
- **Schema permissions:** on Neon, a non-owner role gets `permission denied for schema public` when Flyway tries to create tables. Either run `GRANT CREATE ON SCHEMA public TO <your_role>;` as the database owner (Neon SQL editor), or create a schema owned by your role (`CREATE SCHEMA shawty;`) and set `DB_SCHEMA=shawty`. Flyway creates the tables and its history table in that schema.

**Database migrations (Flyway)**
- Versioned SQL migrations live in `src/main/resources/db/migration/` and run automatically at startup; `V1__init.sql` creates `users`, `links`, `idx_links_user_id`, and their constraints, and `V2__add_user_role.sql` adds `users.role` (`VARCHAR(16) NOT NULL DEFAULT 'USER'`) with the `ck_users_role` check constraint.
- Flyway tracks applied migrations in `<schema>.flyway_schema_history` and only runs new files. To change the schema, add a new file (for example `V2__add_column.sql`). Never edit a migration that has already been applied.
- Hibernate uses `ddl-auto: validate`, so startup fails if the entities and tables drift apart — the migration is the single source of truth for the schema.

**Upstash setup notes**
- Upstash provides a TLS URL of the form `rediss://default:<password>@<host>:6379`. Put that whole value in `REDIS_URL`; Boot enables TLS automatically for `rediss://`.
- Redis connect/command timeouts are set to 5 s. If Redis is unreachable, cache calls fail gracefully and the app falls back to PostgreSQL.

JWT lifetimes are set in `application.yaml` under `app.security.jwt` (`access-token-expiration: 5m`, `refresh-token-expiration: 7d`).

**Roles, admin bootstrap & logging**
- Set `ADMIN_EMAILS=you@example.com` before starting to have that email register as `ADMIN` (existing accounts are not changed). To promote an existing account via SQL: `UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';` — the user then gets the admin role on next login/refresh (an already-issued access token keeps its role for up to 5 minutes).
- Logs are written to `LOG_DIR` (default `logs/`) as JSON Lines in 3 rotating files capped by `LOG_MAX_FILE_SIZE` (default `1MB`). Read them directly on the server or via `GET /api/admin/logs?limit=1000` / `GET /api/admin/logs/{fileName}` with an admin token.

**CORS (optional)**
- Leave `CORS_ALLOWED_ORIGINS` empty when the frontend calls `/api/*` on its own origin and proxies/rewrites those requests to the backend (the browser sees a same-origin call, so no CORS configuration is involved).
- For direct browser requests to the API domain, list the allowed frontend origins: `CORS_ALLOWED_ORIGINS=http://localhost:3000,https://shawty.leshgo.win` (comma-separated exact origins or wildcard patterns like `https://*.vercel.app`; no quotes; avoid `*` in production). Allowed origins get `/api/**` CORS headers on success and error responses, including exposed `Content-Disposition`/`Last-Modified` for log downloads. An `Origin` header from an unlisted origin receives `403`; CORS does not apply to `/actuator/health*`, root redirects, or non-browser clients, and is not a substitute for authentication or rate limiting.

**Health endpoint & UptimeRobot**
- `PublicController` exposes public `/api/health`, `/api/health/liveness`, and `/api/health/readiness` by delegating to Spring Boot Actuator's health endpoint; Actuator's own `/actuator/health*` paths remain available with the same body/status.
- Actuator exposes only the health endpoint (`management.endpoints.web.exposure.include: health`), with `show-components: always`, `show-details: never`, and probes enabled (`management.endpoint.health.probes.enabled: true`). No extra env vars are needed.
- In UptimeRobot, create an **HTTP(s)** monitor for `https://<your-domain>/api/health` (or `https://<your-domain>/actuator/health`; locally `http://localhost:8080/api/health`). Both are public, so no Authorization header is required.
- Recommended monitor settings: interval 5 minutes (also helps keep free-tier hosts awake), and optionally an uptime keyword check for `"status":"UP"` — while HTTP `200` already means `UP` and HTTP `503` means `DOWN` (PostgreSQL or Redis unreachable).
- Use `/api/health` (or `/actuator/health`), not `/liveness`, for dependency monitoring because it includes both PostgreSQL and Redis.

> **Still in progress:** Docker Compose / `Dockerfile`, automated tests, and the worker email queue. See [`Target.md`](Target.md). Never commit real Neon/Upstash credentials or `JWT_SECRET`.

---

## Frontend Integration Guide

This section summarizes what the Next.js frontend ([`frontend/`](frontend/)) needs when integrating with the Shawty API. See [`docs/openapi.yaml`](docs/openapi.yaml) for exact schemas.

1. **Same-origin proxy vs. direct CORS:**
   - **Recommended:** configure Next.js rewrites so `/api/:path*` on the frontend domain proxies to the Spring Boot backend (`https://api-shawty.leshgo.win/api/:path*`). The browser sees same-origin requests, so `CORS_ALLOWED_ORIGINS` can remain empty.
   - **Direct browser calls:** if the frontend calls `https://api-shawty.leshgo.win` directly from the browser, add the frontend origin(s) (e.g. `http://localhost:3000,https://shawty.leshgo.win`) to `CORS_ALLOWED_ORIGINS`.
   - Short-link redirects (`GET /{shortCode}`) should point directly to the backend domain (`https://api-shawty.leshgo.win/{code}` or your short domain) rather than going through a JSON API proxy.

2. **Authentication & JWT refresh flow:**
   - `POST /api/users/register` (`201`) and `POST /api/users/login` (`200`) both return `AuthResponse` (`accessToken`, `refreshToken`, `expiresIn: 300`, `refreshExpiresIn: 604800`, `user: { id, username, email, role }`).
   - Send `Authorization: Bearer <accessToken>` on protected calls (`POST /api/me/links`, `GET /api/me/links`, `GET /api/users/{id}`, `GET /api/admin/**`).
   - When an API call returns `401`, call `POST /api/auth/refresh` with `{ "refreshToken": "..." }` in the JSON body **without** sending the expired `Authorization: Bearer ...` header (the resource-server filter rejects invalid Bearer headers before reaching `/api/auth/refresh`).
   - If `/api/auth/refresh` returns `401`, clear client auth state and prompt the user to sign in again.

3. **Shortening & link listing:**
   - Anonymous visitors call `POST /api/links` with `{ "longUrl": "..." }`; signed-in users call `POST /api/me/links` so the link is attached to their account (`userId`).
   - Submitting a URL that was already shortened globally returns the existing `shortCode` (keeping its original owner `userId`).
   - Use `shortCode` if your UI builds short URLs against a configured public domain, or `shortUrl` for the backend-resolved URL.
   - `GET /api/me/links` returns the current user's links newest first; `expiresAt` is an ISO-8601 UTC timestamp.

4. **Error handling, rate limits & correlation:**
   - Every JSON error (including `401`, `403`, `429`, `503`) uses `{ timestamp, status, error, message }`.
   - On `429 Too Many Requests`, read `Retry-After` (seconds) and `X-RateLimit-Reset` (epoch seconds) to show a retry countdown or disable rapid retries.
   - Optionally pass `X-Request-Id` (`[A-Za-z0-9._-]{1,64}`); the backend echoes it on every response so frontend error reports can be correlated with server logs.

5. **Admin logs UI (`user.role === "ADMIN"`):**
   - Check `user.role === "ADMIN"` before rendering admin navigation (backend enforces `ROLE_ADMIN` on `/api/admin/**`, returning `403` for `USER`).
   - `GET /api/admin/logs?limit=1000` returns metadata + trailing JSON Lines for `shawty.log`, `shawty.1.log`, `shawty.2.log`.
   - `GET /api/admin/logs/{fileName}` returns the raw file text (`text/plain;charset=UTF-8`) with `Last-Modified` and `Content-Disposition: inline`, which the frontend can display or export client-side as `.log`, `.txt`, `.json`, or PDF.

---

## Getting Started

### Prerequisites
- **JDK 21** (Eclipse Adoptium recommended)
- **PostgreSQL** (or a **Neon** project) — required for the app to start
- **Redis** (or an **Upstash** database) — optional at runtime; if unreachable, the app falls back to PostgreSQL
- **Node.js** only if you work on `frontend/` or `worker/`

### Backend

```powershell
# PowerShell (Windows) — point JAVA_HOME at JDK 21
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot'

# --- Configure Neon + Upstash ---
# Create your local .env from the template, then edit it with your real values
Copy-Item .env.example .env

# Compile
.\mvnw.cmd -q -DskipTests compile

# Run from the repo root so ./.env is found
.\mvnw.cmd spring-boot:run

# Verify the full health check (PostgreSQL + Redis) in another terminal
curl.exe http://localhost:8080/api/health
# Same result via Actuator: http://localhost:8080/actuator/health
```

> Prefer shell environment variables? Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_SCHEMA`, `REDIS_URL`, `JWT_SECRET`, `ADMIN_EMAILS`, `CORS_ALLOWED_ORIGINS`, `LOG_DIR`, and `LOG_MAX_FILE_SIZE` in your terminal or IDE run configuration — they override `.env`. With nothing set, the app falls back to local dev defaults (`jdbc:postgresql://localhost:5432/shawty` with `shawty`/`shawty`, `DB_SCHEMA=public`, `redis://localhost:6379`, no admin emails, no CORS origins, `logs/`, `1MB`). The JDBC driver requires the `jdbc:` prefix; Neon connection strings start with `postgresql://`, so convert them. Flyway applies pending migrations from `src/main/resources/db/migration/` on startup, and Hibernate validates the entities against the resulting schema (`ddl-auto: validate`). Logs are created under `logs/` (gitignored) unless `LOG_DIR` is set.

### Frontend (`frontend/`)

```bash
cd frontend
npm install
npm run dev
```

### Worker (`worker/`)

```bash
cd worker
npm install
npm run dev        # local Cloudflare dev via cf CLI
npm run typecheck
npm run build
```

---

## Roadmap

Planned work lives in [`Target.md`](Target.md). Highlights:

- **Near term:** Docker Compose (backend, PostgreSQL, Redis), automated tests, worker email queue, frontend integration, CI pipeline.
- **Scale & reliability:** rate limiting, read replicas, database sharding, cache clustering, load balancing, async job queues, observability, security hardening.
- **Self-hosting / cloud-native:** a dedicated section for VPS deployment with multiple containers, backups and monitoring, Kubernetes (k3s), and CI/CD pipelines.

---

## Documentation

| File | What it covers |
|---|---|
| [`README.md`](README.md) | Public overview: what Shawty is, how it works today, API reference, setup |
| [`Target.md`](Target.md) | Future goals and scaling/infrastructure roadmap (not yet built) |
| [`AGENTS.md`](AGENTS.md) | Internal source of truth: exact implementation details, decisions, work log, and agent protocols |
| [`frontend/AGENTS.md`](frontend/AGENTS.md) | Next.js-specific notes for the frontend |
| [`worker/AGENTS.md`](worker/AGENTS.md) | Hono/Cloudflare-specific notes for the worker |

---

## License

Licensed under the **Apache License 2.0** — see [`LICENSE`](LICENSE).

Built by [@Akarshan-real](https://github.com/Akarshan-real).
