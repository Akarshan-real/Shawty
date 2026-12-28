"use client"

import { useState } from "react";
import Footer from "@/components/Footer";
import Form from "@/components/Form";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";
import { Skeleton } from "@/components/ui/skeleton";
import { toast } from "@/components/ui/toast";
import { useAuthStore } from "@/hooks/useZustand";
import { ApiRequestError, shortenLink, type LinkResponse } from "@/lib/api";

export default function Home() {
  const hasHydrated = useAuthStore((state) => state.hasHydrated);
  const [createdLink, setCreatedLink] = useState<LinkResponse | null>(null);

  const handleShorten = async (longUrl: string) => {
    setCreatedLink(null);
    try {
      const link = await shortenLink(longUrl);
      setCreatedLink(link);
      toast.add({
        type: "success",
        title: "Short link created",
        description: link.shortUrl,
      });
    } catch (err) {
      const message =
        err instanceof ApiRequestError
          ? err.message
          : "Could not reach the server. Please try again.";
      toast.add({
        type: "error",
        title: "Could not shorten URL",
        description: message,
      });
    }
  };

  return (
    <main>
      <BackgroundPaths
        id="upperDiv"
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative pt-24 pb-10"
      >
        <Navbar />

        <div
          id="bgDiv"
          className="relative overflow-hidden py-12 px-6 sm:py-16 sm:px-12 md:px-24 lg:py-24 lg:px-40 rounded-3xl md:rounded-full w-full max-w-[92vw] sm:max-w-[95vw] lg:w-280 min-h-0 md:min-h-130 my-auto flex flex-col justify-center items-center"
        >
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
              }}
              header={<h1 className="text-3xl sm:text-5xl lg:text-6xl text-center">URL Shawt-ner :)</h1>}
            />
          )}
        </div>
      </BackgroundPaths>

      <Footer />
    </main>
  );
}
