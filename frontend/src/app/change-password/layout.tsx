import type { Metadata } from "next";
import type { ReactNode } from "react";

export const metadata: Metadata = {
  title: "Reset Password",
  description: "Reset your Shawty account password using email OTP verification.",
  robots: { index: false, follow: false },
};

export default function ChangePasswordLayout({
  children,
}: {
  children: ReactNode;
}) {
  return children;
}
