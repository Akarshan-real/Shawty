"use client"

import { useState } from "react";
import Footer from "@/components/Footer";
import Form from "@/components/Form";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuthStore } from "@/hooks/useZustand";
import { ApiRequestError, shortenLink, type LinkResponse } from "@/lib/api";

export default function Home() {
  const hasHydrated = useAuthStore((state) => state.hasHydrated);
  const [createdLink, setCreatedLink] = useState<LinkResponse | null>(null);
  const [error, setError] = useState<string | null>(null);

  const handleShorten = async (longUrl: string) => {
    setError(null);
    setCreatedLink(null);
    try {
      const link = await shortenLink(longUrl);
      setCreatedLink(link);
    } catch (err) {
      if (err instanceof ApiRequestError) {
        setError(err.message);
      } else {
        setError("Could not reach the server. Please try again.");
      }
    }
  };

  return (
    <main>
      <BackgroundPaths
        id="upperDiv"
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
      >
        <Navbar />

        <div id="bgDiv" className="relative overflow-hidden py-24 px-40 rounded-full w-280 max-w-[95vw] min-h-130 my-auto flex flex-col justify-center items-center">
          {!hasHydrated ? (
            <div className="w-full max-w-md flex flex-col items-center gap-8">
              <Skeleton className="h-14 w-72 rounded-full" />
              <Skeleton className="h-14 w-full rounded-full" />
              <Skeleton className="h-12 w-full rounded-full" />
            </div>
          ) : (
            <Form
              className="w-full"
              onSubmitUrl={handleShorten}
              resultUrl={createdLink?.shortUrl ?? null}
              onReset={() => {
                setCreatedLink(null);
                setError(null);
              }}
              header={<h1 className="text-6xl">URL Shawt-ner :)</h1>}
              footer={error ? <p role="alert">{error}</p> : null}
            />
          )}
        </div>
      </BackgroundPaths>

      <Footer />
    </main>
  );
}
