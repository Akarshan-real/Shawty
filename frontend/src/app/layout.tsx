import type { Metadata } from "next";
import type { ReactNode } from "react";
import { Geist_Mono, Geist } from "next/font/google";
import localFont from "next/font/local";
import "./globals.css";
import ClickSpark from "@/components/ClickSpark";
import SmoothScroll from "@/components/SmoothScroll";
import TopProgressBar from "@/components/TopProgressBar";
import { Toaster } from "@/components/ui/toast";
import { getSiteUrl } from "@/lib/env";
import { cn } from "@/lib/utils";

const geist = Geist({subsets:['latin'],variable:'--font-sans'});

const lora = localFont({
  src: [
    {
      path: "../../public/fonts/Lora-VariableFont_wght.ttf",
      weight: "400 700",
      style: "normal",
    },
    {
      path: "../../public/fonts/Lora-Italic-VariableFont_wght.ttf",
      weight: "400 700",
      style: "italic",
    },
  ],
  variable: "--font-lora",
  display: "swap",
});

const geistMono = Geist_Mono({
  variable: "--font-geist-mono",
  subsets: ["latin"],
});

const siteUrl = getSiteUrl();

export const metadata: Metadata = {
  metadataBase: new URL(siteUrl),
  title: {
    default: "Shawty — Fast URL Shortener",
    template: "%s | Shawty",
  },
  description:
    "Shorten long URLs into clean 4-character links with SSRF-safe validation, two-way Redis caching, and automatic 7-day hot-link renewal.",
  applicationName: "Shawty",
  keywords: [
    "URL shortener",
    "short link",
    "link shortener",
    "Shawty",
    "custom short URL",
  ],
  authors: [{ name: "Akarshan Chakraborty", url: "https://www.akarshan.me" }],
  creator: "Akarshan Chakraborty",
  alternates: {
    canonical: "/",
  },
  icons: {
    icon: [{ url: "/icons/favicon.jfif", type: "image/jpeg" }],
    shortcut: ["/icons/favicon.jfif"],
    apple: [{ url: "/icons/favicon.jfif" }],
  },
  openGraph: {
    type: "website",
    url: siteUrl,
    siteName: "Shawty",
    title: "Shawty — Fast, Self-Healing URL Shortener",
    description:
      "Shorten long URLs into clean 4-character links with SSRF-safe validation, Redis caching, and automatic hot-link renewal.",
    images: [
      {
        url: "/icons/favicon.jfif",
        alt: "Shawty",
      },
    ],
  },
  twitter: {
    card: "summary",
    title: "Shawty — Fast, Self-Healing URL Shortener",
    description:
      "Shorten long URLs into clean 4-character links with SSRF-safe validation and automatic hot-link renewal.",
    images: ["/icons/favicon.jfif"],
  },
  robots: {
    index: true,
    follow: true,
  },
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html
      lang="en"
      className={cn("h-full", "antialiased", lora.variable, geistMono.variable, "font-sans", geist.variable)}
    >
      <body className="min-h-full flex flex-col font-sans bg-[#030303] text-white">
        <Toaster>
          <TopProgressBar />
          <SmoothScroll>
            <ClickSpark
              sparkColor="#fff"
              shape="line"
              sparkCount={10}
              sparkSize={14}
              sparkRadius={22}
              duration={300}
            >
              <div className="relative z-10 flex min-h-screen w-full flex-col bg-[#030303] text-white">
                {children}
              </div>
            </ClickSpark>
          </SmoothScroll>
        </Toaster>
      </body>
    </html>
  );
}
