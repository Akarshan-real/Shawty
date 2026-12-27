"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import Footer from "@/components/Footer";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";
import { Datatable1 } from "@/components/ui/datatable-1";

export default function ProfileRedirectPage() {
  const router = useRouter();

  useEffect(() => {
    router.replace("/profile/links");
  }, [router]);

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
