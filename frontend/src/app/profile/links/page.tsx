"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import Footer from "@/components/Footer";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";
import { Datatable1 } from "@/components/ui/datatable-1";
import { toast } from "@/components/ui/toast";
import { useAuthStore } from "@/hooks/useZustand";
import {
  ApiRequestError,
  deleteMyLink,
  listMyLinks,
  type LinkResponse,
} from "@/lib/api";

export default function ProfileLinksPage() {
  const router = useRouter();
  const user = useAuthStore((state) => state.user);
  const accessToken = useAuthStore((state) => state.accessToken);
  const hasHydrated = useAuthStore((state) => state.hasHydrated);

  const [links, setLinks] = useState<LinkResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [deletingCode, setDeletingCode] = useState<string | null>(null);

  useEffect(() => {
    if (!hasHydrated) {
      return;
    }
    if (!accessToken || !user) {
      router.replace("/login");
      return;
    }

    let cancelled = false;
    setLoading(true);

    listMyLinks()
      .then((myLinks) => {
        if (!cancelled) {
          setLinks(myLinks);
        }
      })
      .catch((err) => {
        if (cancelled) {
          return;
        }
        toast.add({
          type: "error",
          title: "Failed to load links",
          description:
            err instanceof ApiRequestError
              ? err.message
              : "Could not load your links.",
        });
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [hasHydrated, accessToken, user, router]);

  const handleDeleteLink = async (shortCode: string) => {
    setDeletingCode(shortCode);
    try {
      await deleteMyLink(shortCode);
      setLinks((prev) => prev.filter((link) => link.shortCode !== shortCode));
      toast.add({
        type: "success",
        title: "Link deleted",
        description: `/${shortCode} has been removed.`,
      });
    } catch (err) {
      const message =
        err instanceof ApiRequestError
          ? err.message
          : "Could not delete short link.";
      toast.add({
        type: "error",
        title: "Delete failed",
        description: message,
      });
    } finally {
      setDeletingCode(null);
    }
  };

  if (!hasHydrated || !accessToken || !user) {
    return (
      <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
        <BackgroundPaths
          id="upperDiv"
          className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
        >
          <Navbar />
          <main className="w-full max-w-5xl mx-auto px-4 pt-24 pb-16 flex flex-col gap-4">
            <Datatable1 links={[]} loading={true} />
          </main>
        </BackgroundPaths>
        <Footer />
      </div>
    );
  }

  return (
    <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
      <BackgroundPaths
        id="upperDiv"
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
      >
        <Navbar />

        <main className="w-full max-w-5xl mx-auto px-4 pt-24 pb-16 flex flex-col gap-4">
          <Datatable1
            links={links}
            loading={loading}
            deletingCode={deletingCode}
            onDelete={handleDeleteLink}
          />
        </main>
      </BackgroundPaths>

      <Footer />
    </div>
  );
}
