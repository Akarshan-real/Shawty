import type { Metadata } from "next";
import Link from "next/link";
import Footer from "@/components/Footer";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";

export const metadata: Metadata = {
  title: "Privacy Policy",
  description: "Privacy Policy explaining what data Shawty stores, caches, and redacts.",
  alternates: { canonical: "/privacy" },
};

export default function PrivacyPage() {
  return (
    <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
      <BackgroundPaths
        id="upperDiv"
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
      >
        <Navbar />

        <main className="w-full max-w-3xl mx-auto px-4 pt-28 pb-16 flex flex-col gap-6">
          <section className="rounded-3xl border border-white/15 bg-[rgba(135,135,135,0.13)] p-6 sm:p-10 flex flex-col gap-6">
            <div>
              <p className="text-xs uppercase tracking-[0.25em] text-white/50">
                Legal
              </p>
              <h1 className="mt-2 text-3xl sm:text-4xl font-semibold text-white">
                Privacy Policy
              </h1>
              <p className="mt-2 text-xs text-white/50">
                Effective 2026 · Shawty URL Shortener
              </p>
            </div>

            <div className="flex flex-col gap-5 text-sm leading-relaxed text-white/80">
              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  1. Information We Store
                </h2>
                <p>
                  When you create an account, we store your username, email
                  address, BCrypt-hashed password, role, selected avatar, and
                  account creation timestamp. When you shorten a URL, we store
                  the destination URL, generated 4-character short code,
                  creation and expiration timestamps, and (when signed in) your
                  user ID.
                </p>
              </div>

              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  2. Caching, Rate Limits &amp; Logs
                </h2>
                <p>
                  We use Redis to cache active links, count short-link hits for
                  expiry renewal, and enforce rate limits using SHA-256 hashes of
                  client IPs and account identifiers. Server logs intentionally
                  redact passwords, tokens, authorization headers, request
                  bodies, and raw destination URLs.
                </p>
              </div>

              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  3. Browser Storage &amp; Third-Party Services
                </h2>
                <p>
                  The web app stores your JWT session and profile summary in
                  browser <code className="text-white">localStorage</code>{" "}
                  without third-party advertising trackers. Backend infrastructure
                  and transactional emails rely on PostgreSQL (Neon), Redis
                  (Upstash), Cloudflare Workers, and Resend.
                </p>
              </div>

              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  4. Your Controls
                </h2>
                <p>
                  You can update your username, email, avatar, and password or
                  delete your shortened links anytime from your{" "}
                  <Link href="/profile/settings" className="text-white underline">
                    Settings
                  </Link>{" "}
                  and{" "}
                  <Link href="/profile/links" className="text-white underline">
                    My Links
                  </Link>{" "}
                  pages.
                </p>
              </div>

              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  5. Contact
                </h2>
                <p>
                  Questions or data requests can be sent to{" "}
                  <a
                    href="mailto:akarshanchakraborty@gmail.com?subject=Shawty%20Privacy%20Request"
                    className="text-white underline"
                  >
                    akarshanchakraborty@gmail.com
                  </a>
                  . See also our{" "}
                  <Link href="/terms" className="text-white underline">
                    Terms of Service
                  </Link>
                  .
                </p>
              </div>
            </div>
          </section>
        </main>
      </BackgroundPaths>

      <Footer />
    </div>
  );
}
