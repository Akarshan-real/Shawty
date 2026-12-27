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
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
      >
        <Navbar />

        <div className="py-24 px-40 rounded-full bg-[rgba(135,135,135,0.13)] w-280 max-w-[95vw] min-h-130 my-auto flex flex-col justify-center items-center gap-6 text-center">
          <span className="text-sm uppercase tracking-[0.3em] text-white/50">Error</span>
          <h1 className="text-5xl">Something went wrong</h1>
          <p className="max-w-md text-white/70">
            {error.message || "An unexpected error occurred."}
          </p>

          <div className="flex items-center gap-4">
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
