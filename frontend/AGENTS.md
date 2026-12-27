<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->

<!-- BEGIN:nextjs-agent-upgrade -->

## Next.js upgrade reminders

Upgrade reminders emitted by this project's installed Next.js CLI during `next dev` or `next build` are part of the `experimental.agentUpgrade` workflow. Follow these reminders' instructions while respecting user instructions declining upgrades.

<!-- END:nextjs-agent-upgrade -->

---

## Shawty Frontend Work Log & Notes

- **Fonts (`app/layout.tsx`, `app/globals.css`):** Configured `Lora` variable fonts (`Lora-VariableFont_wght.ttf`, `Lora-Italic-VariableFont_wght.ttf`) via `next/font/local` (`--font-lora`) as the global `--font-sans` / `--font-serif` font.
- **Scoped Background (`#upperDiv` + `components/kokonutui/background-paths.tsx`):** Removed `<BackgroundPaths>` from `app/layout.tsx` (plain `#030303` backdrop) and wrapped each page's upper section (`#upperDiv` above `<Footer />`) in `<BackgroundPaths>` across `page.tsx`, `login`, `signup`, `profile/*`, `admin/logs`, `not-found.tsx`, and `error.tsx` so background lines never bleed into the footer.
- **Smooth Scroll (`components/SmoothScroll.tsx`, `app/layout.tsx`):** Global `Lenis` (`autoRaf: true`, destroyed on unmount) wrapping the app in `layout.tsx`.
- **Top Progress Bar (`components/TopProgressBar.tsx`, `app/layout.tsx`):** Fixed `2px` glowing white navigation progress bar at the top of the viewport, triggering on internal link clicks and completing on `usePathname()`/`useSearchParams()` updates.
- **Auth State & HTTP Client:**
  - `hooks/useZustand.ts`: `useAuthStore` persisted to `localStorage` (`"shawty-auth"`) storing `user`, `accessToken`, `refreshToken`, `accessTokenExpiresAt`, and `hasHydrated`.
  - `hooks/useAxios.ts`: `api` Axios instance + `useAxios()` with request interceptor (`Authorization: Bearer`) and single-flight `401` refresh interceptor (`POST /api/auth/refresh` without stale Bearer header) + `ApiRequestError` normalization.
  - `lib/api.ts`: `registerUser`, `loginUser`, `shortenLink`, `listMyLinks`, `getMe`, `updateProfile`, `changePassword`, `forgotPassword`, `resetPassword`, `requestAccountDeleteOtp`, `deleteAccount`, `deleteMyLink`, `getAdminLogs`, `getAdminLogRaw`.
- **Proxy & Env (`next.config.ts`, `.env`, `.env.example`):** `/api/:path*` rewrite to `BACKEND_URL` (default `http://localhost:8080`, prod `https://api-shawty.leshgo.win`).
- **Components & Pages:**
  - `components/Navbar.tsx` & `components/Profile.tsx`: Reads `useAuthStore` (`hasHydrated`), renders a `36×36` `Skeleton` placeholder while hydrating (preventing a `Log In`/`Sign Up` flash), displays `Log in` / `Sign Up` when signed out, and `<Profile />` (clickable `36×36` PFP avatar opening a spring-animated dropdown with `Home` when not on `/`, `Links` → `/profile/links`, `Settings` → `/profile/settings`, `Logs` → `/admin/logs` for `ADMIN`, and `Log out`, with smooth `cubic-bezier(0.22,1,0.36,1)` hover transitions) when signed in.
  - `components/Input.tsx`: Accepts `ComponentPropsWithRef<"input">`.
  - `components/Form.tsx`: `react-hook-form` validation (`4–2000` chars, `http://`/`https://`), `hover-input` (`components/ui/hover-input.tsx`) inside `#seeThroughDiv` cutout pill (fills in and expands when focused/non-empty), `CopyCode` (`components/ui/text-copy.tsx`) shown on success, and `LiquidButton` (`components/ui/liquid-button.tsx`, `variant="dark"`) toggling between `Generate` (with `Swirling` loader while `isSubmitting`) and `Generate New`.
  - `components/swirling.tsx`: `Swirling` SVG spinner rendered inside disabled submit/update `LiquidButton` states across `Form.tsx`, `avtar-picker.tsx`, `profile/settings/page.tsx`, `login/page.tsx`, and `signup/page.tsx`; submit buttons also stay disabled when required fields are empty or unchanged (`Save Profile`, `Save Avatar`, `Update Password`, `Generate`, `Log in`, `Sign Up`).
  - `components/ui/text-copy.tsx`: `CopyCode` updated with `"use client"`, `value`/`copiedLabel`/`className` props, `type="button"` on Copy, and dark inline pill layout.
  - `components/ui/avtar-picker.tsx`: Updated `AvatarPicker` to accept controlled props (`value`, `username`, `saving`, `onSave`) over the 21 `PFP_OPTIONS` (`/pfps/<name>.webp` from `types/Pfp.ts`) with dark theme styling, rotation preview animation, and explicit `Save Avatar` button (no API call on thumbnail click).
  - `components/ui/datatable-1.tsx` & `components/ui/datatable-1-utils/`: Installed shadcn primitives (`avatar`, `badge`, `button`, `card`, `checkbox`, `dropdown-menu`, `table`, `skeleton`) + `lucide-react` and adapted `Datatable1` (with dark styling, `Skeleton` loading rows, `Swirling` delete spinner, search filtering, pagination, copy, open, and delete actions) to display `LinkResponse[]` on `/profile/links`.
  - `app/profile/page.tsx`, `app/profile/links/page.tsx`, `app/profile/settings/page.tsx`: Split `/profile` into separate auth-guarded pages (`/profile` redirects to `/profile/links`). `/profile/links` renders `Datatable1` (`GET /api/me/links`, copy, open, search, pagination, `DELETE /api/me/links/{shortCode}`, widened `w-48` actions menu without row highlight). `/profile/settings` aligns all sections to `max-w-3xl` with `64×64` profile header + dropdown `AvatarPicker` (`Change Avatar` / `Save Avatar`, fixed `w-48` preview column), fixed `min-h-[340px]` Account Details (gated behind `Change Details`) and Change Password (gated behind `Change Password`, `PUT /api/me/password` + `Forgot password?` link to `/change-password`) with `300ms` transitions, and Danger Zone OTP account deletion (`POST /api/me/delete-otp` → `DELETE /api/me`, clearing auth and leaving links anonymous).
  - `app/globals.css`: Added dark-themed custom scrollbar rules (`::-webkit-scrollbar*` + `scrollbar-width`/`scrollbar-color` matching `#030303` and translucent white pill thumbs).
  - `components/ui/hover-input.tsx`: Updated to accept `ComponentPropsWithRef<"input">`, pass `value` to `<input>`, chain `onFocus`/`onBlur` so `react-hook-form` doesn't overwrite the floating label state, and render an icon-only animated eye toggle (`pathLength` `1 ↔ 0` on slash `<motion.path d="M3 21L20 4" />`, subtle scale on hover) whenever `type="password"`.
- `app/change-password/page.tsx`: Public 3-step OTP password-reset flow (`POST /api/auth/forgot-password` → `POST /api/auth/reset-password` with 60 s resend cooldown, animated eye toggle, and auto-filled email when signed in).
  - `app/login/page.tsx` & `app/signup/page.tsx`: `react-hook-form` auth pages using `HoverInput` (`hover-input.tsx`), `LiquidButton`, `Skeleton` hydration state, `/icons/*.png` auth artwork, `Forgot password?` link to `/change-password`, and `w-280 max-w-[95vw] min-h-130` centered pill containers matching `#bgDiv`.
  - `app/not-found.tsx` & `app/error.tsx`: Centered `w-280 max-w-[95vw] min-h-130` pill 404 and error boundary pages matching the dark theme with `LiquidButton` actions.
  - `app/admin/logs/page.tsx`: Admin-only (`role === "ADMIN"`, else `403` pill) log viewer loading `GET /api/admin/logs`, with rotating file tabs (`shawty.log`, `shawty.1.log`, `shawty.2.log`), animated `layoutId` level pills, `useDeferredValue` search, `50`-row pagination (`Datatable1Pagination`), hoisted `Intl.DateTimeFormat`, `data-lenis-prevent` scroll container, `Skeleton` loading states, `<Swirling />` refresh/download spinners, and `.log`/`.txt`/`.json` (via `GET /api/admin/logs/{fileName}`) + printable PDF export.
  - `components/Footer.tsx`: Interactive 2D canvas `HalftoneWordmarkFooter` (`wordmark = "shawty"`, transparent background, pointer-repelled halftone dots, shock-ring click effect, **Product / Legal / Connect** columns using Next `<Link>` for internal routes, `mailto:`, and `target="_blank"` external links, plus `Back to top` button).
  - `app/terms/page.tsx` & `app/privacy/page.tsx`: Static dark-themed legal pages inside `#upperDiv` + `<Footer />` covering acceptable use, 7-day link lifecycle/auto-renewal, Redis caching/redaction, `localStorage`, and contact links, with per-page `Metadata`.
  - **SEO & Metadata (`app/layout.tsx`, `app/robots.ts`, `app/sitemap.ts`, `app/manifest.ts`, route `layout.tsx` files):** Configured `metadataBase: https://shawty.leshgo.win`, `title.template: "%s | Shawty"`, OpenGraph/Twitter tags, `/icons/favicon.jfif` icon (removed default `src/app/favicon.ico`), `/robots.txt`, `/sitemap.xml`, `/manifest.webmanifest`, and per-route metadata across `/login`, `/signup`, `/change-password`, `/profile`, `/profile/links`, `/profile/settings`, and `/admin/logs` (`noindex` on private/auth-gated pages).
  - `src/proxy.ts`: Next.js 16 proxy propagating `x-request-id` and setting baseline security headers.
