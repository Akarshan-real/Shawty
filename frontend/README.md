# Shawty — Frontend

Modern dark-themed web client for the **Shawty** URL shortener, built with **Next.js 16**, **React 19**, **Tailwind CSS 4**, and **TypeScript**.

- **Live App:** [shawty.leshgo.win](https://shawty.leshgo.win)
- **Backend API:** Spring Boot 4 (`../`) — proxied via Next.js rewrites (`/api/*` & `/:shortCode([0-9A-Za-z]{4})`)

---

## Features

- **Instant URL Shortening (`/`):** Centered pill card with an interactive `#seeThroughDiv` cutout over animated `BackgroundPaths`, `react-hook-form` + `Zod` validation (`http`/`https`, `4–2000` chars), loading spinner (`Swirling`), and `CopyCode` short-URL output.
- **JWT Authentication (`/login`, `/signup`):** Persisted `Zustand` auth state (`localStorage`) with automatic single-flight token refresh on `401` (`POST /api/auth/refresh`) and animated eye-slash password toggles.
- **OTP Verification Flows (`/change-password`, `/profile/settings`):**
  - 3-step forgot/reset password flow with 6-digit `InputOTP`, 60-second resend cooldown, and auto-filled email when signed in.
  - Danger Zone OTP-verified account deletion (`POST /api/me/delete-otp` → `DELETE /api/me`).
- **User Dashboard (`/profile/links`, `/profile/settings`):**
  - **My Links:** Searchable, paginated `Datatable1` with copy, open, and delete actions plus skeleton loading states.
  - **Settings:** 21-character `/pfps/*.webp` `AvatarPicker` (`luffy` default), editable username/email, and password update.
- **Admin Log Viewer (`/admin/logs`):** Role-gated (`ADMIN`) JSON Lines log viewer for rotating files (`shawty.log`, `shawty.1.log`, `shawty.2.log`) with level filters, deferred search, pagination, and `.log` / `.txt` / `.json` / PDF export.
- **Polish & UX:**
  - Interactive 2D canvas halftone `"shawty"` wordmark footer (`HalftoneWordmarkFooter`)
  - `Lenis` smooth scrolling & top route-navigation progress bar (`TopProgressBar`)
  - Bottom-right `Toast` notifications for all API success/error feedback
  - Full Next.js SEO metadata, `/robots.txt`, `/sitemap.xml`, and `/manifest.webmanifest`

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Framework | Next.js `16.5.3` (App Router, React Compiler) |
| UI & Styling | React `19.3.1`, Tailwind CSS `4`, `shadcn`, `@base-ui/react`, `lucide-react` |
| Animation & Scroll | `motion`, `lenis`, custom 2D Canvas halftone & path backgrounds |
| Forms & Validation | `react-hook-form`, `zod` `4.x` (`src/lib/schemas.ts`), `input-otp` |
| State & HTTP | `zustand` (persisted), `axios` (Bearer + refresh interceptors) |
| Typography | Local `Lora` variable font + `Geist` / `Geist Mono` |

---

## Routes

| Route | Access | Purpose |
| --- | --- | --- |
| `/` | Public | Guest & authenticated URL shortener |
| `/login` | Public | Username/email login + forgot password link |
| `/signup` | Public | Account registration |
| `/change-password` | Public | 3-step OTP password reset |
| `/profile` | Authenticated | Redirects to `/profile/links` |
| `/profile/links` | Authenticated | Manage, copy, and delete your short links |
| `/profile/settings` | Authenticated | Avatar picker, profile details, password change, OTP account deletion |
| `/admin/logs` | `ADMIN` only | Rotating backend JSON Lines log viewer & exporter |
| `/terms`, `/privacy` | Public | Terms of Service & Privacy Policy |

---

## Environment Setup

Copy `.env.example` to `.env` (gitignored):

```bash
cp .env.example .env
```

A single `PROD` boolean switches all environment URLs automatically:

| Variable | `PROD=false` (Local Dev) | `PROD=true` (Production) |
| --- | --- | --- |
| Backend rewrite target | `http://localhost:8080` | `https://api-shawty.leshgo.win` |
| Canonical site URL | `http://localhost:3000` | `https://shawty.leshgo.win` |

Optional overrides (`BACKEND_URL`, `NEXT_PUBLIC_SITE_URL`, `NEXT_PUBLIC_API_BASE_URL`) can be left blank to follow `PROD`.
