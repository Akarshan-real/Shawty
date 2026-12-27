import type { Metadata } from "next";
import Link from "next/link";
import Footer from "@/components/Footer";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";

export const metadata: Metadata = {
  title: "Terms of Service",
  description: "Terms of Service and acceptable use rules for Shawty URL Shortener.",
  alternates: { canonical: "/terms" },
};

export default function TermsPage() {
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
                Terms of Service
              </h1>
              <p className="mt-2 text-xs text-white/50">
                Effective 2026 · Shawty URL Shortener
              </p>
            </div>

            <div className="flex flex-col gap-5 text-sm leading-relaxed text-white/80">
              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  1. Acceptable Use
                </h2>
                <p>
                  You may only shorten valid public HTTP or HTTPS URLs that you
                  have the right to share. Using Shawty for phishing, malware
                  distribution, spam, harassment, automated scraping, or
                  bypassing rate limits or network protections is prohibited.
                </p>
              </div>

              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  2. Link Lifetime &amp; Validation
                </h2>
                <p>
                  Newly created links have a default lifetime of 7 days. Active,
                  healthy links may renew automatically near expiry, while
                  unreachable or unhealthy destinations may expire early and
                  return HTTP 410 Gone. Global URL deduplication means submitting
                  an existing active URL returns its existing short code.
                </p>
              </div>

              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  3. Accounts &amp; Moderation
                </h2>
                <p>
                  You are responsible for safeguarding your account password and
                  for links created under your account. We reserve the right to
                  disable or remove links that violate these terms or pose a
                  security risk.
                </p>
              </div>

              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  4. Disclaimer
                </h2>
                <p>
                  Shawty is provided &ldquo;as is&rdquo; without warranties of
                  uptime, permanence, or uninterrupted availability. We are not
                  responsible for the content or safety of third-party
                  destinations linked through short URLs.
                </p>
              </div>

              <div>
                <h2 className="text-base font-medium text-white mb-1">
                  5. Abuse &amp; Contact
                </h2>
                <p>
                  To report an abusive short link or ask questions about these
                  terms, email{" "}
                  <a
                    href="mailto:akarshanchakraborty@gmail.com?subject=Shawty%20Abuse%20Report"
                    className="text-white underline"
                  >
                    akarshanchakraborty@gmail.com
                  </a>
                  . See also our{" "}
                  <Link href="/privacy" className="text-white underline">
                    Privacy Policy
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
