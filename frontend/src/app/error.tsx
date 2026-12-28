"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import Footer from "@/components/Footer";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";
import { LiquidButton } from "@/components/ui/liquid-button";

interface ErrorPageProps {
  error: Error & { digest?: string };
  reset: () => void;
}

export default function ErrorPage({ error, reset }: ErrorPageProps) {
  const router = useRouter();

  useEffect(() => {
    console.error("App route error:", error);
  }, [error]);

  return (
    <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
      <BackgroundPaths
        id="upperDiv"
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative pt-24 pb-10"
      >
        <Navbar />

        <div className="py-12 px-6 sm:py-16 sm:px-12 md:px-24 lg:py-24 lg:px-40 rounded-3xl md:rounded-full bg-[rgba(135,135,135,0.13)] w-full max-w-[92vw] sm:max-w-[95vw] lg:w-280 min-h-0 md:min-h-130 my-auto flex flex-col justify-center items-center gap-6 text-center">
          <span className="text-sm uppercase tracking-[0.3em] text-white/50">Error</span>
          <h1 className="text-3xl sm:text-5xl">Something went wrong</h1>
          <p className="max-w-md text-white/70">
            {error.message || "An unexpected error occurred."}
          </p>

          <div className="flex flex-wrap items-center justify-center gap-4">
            <LiquidButton type="button" variant="dark" onClick={reset} className="px-8">
              Try again
            </LiquidButton>
            <LiquidButton
              type="button"
              variant="dark"
              onClick={() => router.push("/")}
              className="px-8"
            >
              Back to Home
            </LiquidButton>
          </div>
        </div>
      </BackgroundPaths>

      <Footer />
    </div>
  );
}
