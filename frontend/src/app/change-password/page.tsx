"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { AnimatePresence, motion } from "motion/react";
import { useForm } from "react-hook-form";
import { REGEXP_ONLY_DIGITS } from "input-otp";
import Footer from "@/components/Footer";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";
import { Swirling } from "@/components/swirling";
import { Input as HoverInput } from "@/components/ui/hover-input";
import {
  InputOTP,
  InputOTPGroup,
  InputOTPSeparator,
  InputOTPSlot,
} from "@/components/ui/input-otp";
import { LiquidButton } from "@/components/ui/liquid-button";
import { Skeleton } from "@/components/ui/skeleton";
import { toast } from "@/components/ui/toast";
import { useAuthStore } from "@/hooks/useZustand";
import { ApiRequestError, forgotPassword, resetPassword, verifyResetOtp } from "@/lib/api";
import { forgotPasswordSchema, newPasswordFormSchema } from "@/lib/schemas";
import { zodResolver } from "@/lib/zod-resolver";

interface EmailFormValues {
  email: string;
}

interface NewPasswordFormValues {
  newPassword: string;
}

export default function ChangePasswordPage() {
  const user = useAuthStore((state) => state.user);
  const accessToken = useAuthStore((state) => state.accessToken);
  const hasHydrated = useAuthStore((state) => state.hasHydrated);

  const [step, setStep] = useState<"email" | "verify" | "new-password" | "done">("email");
  const [targetEmail, setTargetEmail] = useState("");
  const [otp, setOtp] = useState("");
  const [verifyingOtp, setVerifyingOtp] = useState(false);
  const [resendCooldown, setResendCooldown] = useState(0);
  const [resending, setResending] = useState(false);

  const {
    register: registerEmail,
    handleSubmit: handleEmailSubmit,
    setValue: setEmailValue,
    watch: watchEmail,
    formState: { errors: emailErrors, isSubmitting: emailSubmitting },
  } = useForm<EmailFormValues>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: "" },
  });

  const {
    register: registerNewPassword,
    handleSubmit: handleNewPasswordSubmit,
    reset: resetNewPasswordForm,
    watch: watchNewPassword,
    formState: { errors: newPasswordErrors, isSubmitting: newPasswordSubmitting },
  } = useForm<NewPasswordFormValues>({
    resolver: zodResolver(newPasswordFormSchema),
    defaultValues: { newPassword: "" },
  });

  const emailValue = watchEmail("email") ?? "";
  const newPasswordValue = watchNewPassword("newPassword") ?? "";

  useEffect(() => {
    if (hasHydrated && user?.email) {
      setEmailValue("email", user.email);
    }
  }, [hasHydrated, user?.email, setEmailValue]);

  useEffect(() => {
    if (resendCooldown <= 0) {
      return;
    }
    const timer = setInterval(() => {
      setResendCooldown((prev) => Math.max(0, prev - 1));
    }, 1000);
    return () => clearInterval(timer);
  }, [resendCooldown]);

  const onSubmitEmail = async (values: EmailFormValues) => {
    const trimmedEmail = values.email.trim();
    try {
      const res = await forgotPassword(trimmedEmail);
      setTargetEmail(trimmedEmail);
      setResendCooldown(res.resendAfterSeconds);
      setOtp("");
      resetNewPasswordForm({ newPassword: "" });
      setStep("verify");
      toast.add({
        type: "success",
        title: "Code sent",
        description: res.message,
      });
    } catch (err) {
      const message =
        err instanceof ApiRequestError
          ? err.message
          : "Could not send verification code.";
      toast.add({
        type: "error",
        title: "Could not send code",
        description: message,
      });
    }
  };

  const handleResend = async () => {
    if (!targetEmail || resendCooldown > 0 || resending) {
      return;
    }
    setResending(true);
    try {
      const res = await forgotPassword(targetEmail);
      setResendCooldown(res.resendAfterSeconds);
      toast.add({
        type: "success",
        title: "Code resent",
        description: "Verification code re-sent.",
      });
    } catch (err) {
      toast.add({
        type: "error",
        title: "Could not resend code",
        description:
          err instanceof ApiRequestError
            ? err.message
            : "Could not resend verification code.",
      });
    } finally {
      setResending(false);
    }
  };

  const handleVerifyOtp = async (code: string) => {
    if (verifyingOtp || !/^\d{6}$/.test(code)) {
      return;
    }
    setVerifyingOtp(true);
    try {
      await verifyResetOtp({
        email: targetEmail,
        otp: code,
      });
      toast.add({
        type: "success",
        title: "Code verified",
        description: "Enter your new password below.",
      });
      setStep("new-password");
    } catch (err) {
      setOtp("");
      toast.add({
        type: "error",
        title: "Verification failed",
        description:
          err instanceof ApiRequestError
            ? err.message
            : "Invalid or expired verification code.",
      });
    } finally {
      setVerifyingOtp(false);
    }
  };

  const onSubmitNewPassword = async (values: NewPasswordFormValues) => {
    try {
      await resetPassword({
        email: targetEmail,
        otp: otp.trim(),
        newPassword: values.newPassword,
      });
      setStep("done");
      toast.add({
        type: "success",
        title: "Password updated",
        description: "You can now sign in with your new password.",
      });
    } catch (err) {
      const message =
        err instanceof ApiRequestError
          ? err.message
          : "Could not reset password.";
      toast.add({
        type: "error",
        title: "Reset failed",
        description: message,
      });
    }
  };

  const isLoggedIn = hasHydrated && Boolean(user && accessToken);

  return (
    <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
      <BackgroundPaths
        id="upperDiv"
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative pt-24 pb-10"
      >
        <Navbar />

        <div className="py-12 px-6 sm:py-16 sm:px-12 md:px-24 rounded-3xl md:rounded-full bg-[rgba(135,135,135,0.13)] w-full max-w-[92vw] sm:max-w-[95vw] lg:w-280 min-h-0 md:min-h-130 my-auto flex flex-col justify-center items-center">
          {!hasHydrated ? (
            <div className="w-80 flex flex-col items-center gap-6">
              <Skeleton className="h-10 w-56 rounded-full" />
              <Skeleton className="h-12 w-full rounded-md" />
              <Skeleton className="h-12 w-full rounded-full" />
            </div>
          ) : (
            <AnimatePresence mode="wait" initial={false}>
              {step === "email" && (
                <motion.form
                  key="step-email"
                  initial={{ opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -8 }}
                  transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
                  onSubmit={handleEmailSubmit(onSubmitEmail)}
                  noValidate
                  className="w-full max-w-sm flex flex-col items-center gap-6"
                >
                  <div className="text-center">
                    <h1 className="text-3xl sm:text-4xl font-semibold">
                      Reset Password
                    </h1>
                    <p className="mt-2 text-xs text-white/60">
                      Enter your account email to receive a 6-digit code.
                    </p>
                  </div>

                  <div className="w-full pt-2">
                    <HoverInput
                      className="w-full"
                      type="email"
                      label="Email"
                      value={emailValue}
                      autoComplete="email"
                      {...registerEmail("email")}
                    />
                    {emailErrors.email && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {emailErrors.email.message}
                      </p>
                    )}
                  </div>

                  <LiquidButton
                    type="submit"
                    variant="dark"
                    disabled={emailSubmitting || !emailValue.trim()}
                    className="w-full"
                  >
                    {emailSubmitting ? (
                      <>
                        <Swirling className="size-4 shrink-0" />
                        Sending...
                      </>
                    ) : (
                      "Send Code"
                    )}
                  </LiquidButton>

                  <Link
                    href={isLoggedIn ? "/profile/settings" : "/login"}
                    className="text-xs text-white/65 hover:text-white underline"
                  >
                    {isLoggedIn ? "Back to Settings" : "Back to Log in"}
                  </Link>
                </motion.form>
              )}

              {step === "verify" && (
                <motion.div
                  key="step-verify"
                  initial={{ opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -8 }}
                  transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
                  className="w-full max-w-sm flex flex-col items-center gap-6"
                >
                  <div className="text-center">
                    <h1 className="text-3xl sm:text-4xl font-semibold">
                      Enter Code
                    </h1>
                    <p className="mt-2 text-xs text-white/60 break-all">
                      Sent to {targetEmail}
                    </p>
                  </div>

                  <div className="w-full flex flex-col items-center gap-3 pt-1">
                    <span className="text-xs text-white/60">
                      6-digit verification code
                    </span>
                    <InputOTP
                      maxLength={6}
                      pattern={REGEXP_ONLY_DIGITS}
                      value={otp}
                      disabled={verifyingOtp}
                      onChange={(value) => {
                        setOtp(value);
                        if (value.length === 6) {
                          void handleVerifyOtp(value);
                        }
                      }}
                      autoComplete="one-time-code"
                    >
                      <InputOTPGroup>
                        <InputOTPSlot index={0} />
                        <InputOTPSlot index={1} />
                        <InputOTPSlot index={2} />
                      </InputOTPGroup>
                      <InputOTPSeparator className="text-white/40" />
                      <InputOTPGroup>
                        <InputOTPSlot index={3} />
                        <InputOTPSlot index={4} />
                        <InputOTPSlot index={5} />
                      </InputOTPGroup>
                    </InputOTP>

                    {verifyingOtp && (
                      <div className="flex items-center gap-2 text-xs text-white/75 pt-1">
                        <Swirling className="size-4 shrink-0" />
                        <span>Verifying code...</span>
                      </div>
                    )}
                  </div>

                  <div className="flex items-center gap-4 text-xs text-white/65">
                    <button
                      type="button"
                      disabled={resendCooldown > 0 || resending || verifyingOtp}
                      onClick={handleResend}
                      className="hover:text-white underline disabled:opacity-50 cursor-pointer disabled:cursor-default"
                    >
                      {resending
                        ? "Resending..."
                        : resendCooldown > 0
                          ? `Resend in ${resendCooldown}s`
                          : "Resend code"}
                    </button>
                    <span>·</span>
                    <button
                      type="button"
                      disabled={verifyingOtp}
                      onClick={() => {
                        setOtp("");
                        setStep("email");
                      }}
                      className="hover:text-white underline cursor-pointer disabled:opacity-50"
                    >
                      Use another email
                    </button>
                  </div>
                </motion.div>
              )}

              {step === "new-password" && (
                <motion.form
                  key="step-new-password"
                  initial={{ opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -8 }}
                  transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
                  onSubmit={handleNewPasswordSubmit(onSubmitNewPassword)}
                  noValidate
                  className="w-full max-w-sm flex flex-col items-center gap-5"
                >
                  <div className="text-center">
                    <h1 className="text-3xl sm:text-4xl font-semibold">
                      New Password
                    </h1>
                    <p className="mt-2 text-xs text-white/60 break-all">
                      Verified for {targetEmail}
                    </p>
                  </div>

                  <div className="w-full pt-2">
                    <HoverInput
                      className="w-full"
                      type="password"
                      label="New Password (6-16 chars)"
                      value={newPasswordValue}
                      autoComplete="new-password"
                      {...registerNewPassword("newPassword")}
                    />
                    {newPasswordErrors.newPassword && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {newPasswordErrors.newPassword.message}
                      </p>
                    )}
                  </div>

                  <LiquidButton
                    type="submit"
                    variant="dark"
                    disabled={newPasswordSubmitting || !newPasswordValue}
                    className="w-full"
                  >
                    {newPasswordSubmitting ? (
                      <>
                        <Swirling className="size-4 shrink-0" />
                        Saving...
                      </>
                    ) : (
                      "Save Password"
                    )}
                  </LiquidButton>

                  <button
                    type="button"
                    onClick={() => {
                      setOtp("");
                      setStep("email");
                    }}
                    className="text-xs text-white/65 hover:text-white underline cursor-pointer"
                  >
                    Use another email
                  </button>
                </motion.form>
              )}

              {step === "done" && (
                <motion.div
                  key="step-done"
                  initial={{ opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -8 }}
                  transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
                  className="w-full max-w-sm flex flex-col items-center gap-5 text-center"
                >
                  <h1 className="text-3xl sm:text-4xl font-semibold">
                    Password Updated
                  </h1>
                  <p className="text-sm text-white/70">
                    Your password has been reset. You can now sign in with your
                    new password.
                  </p>
                  <Link
                    href={isLoggedIn ? "/profile/settings" : "/login"}
                    className="w-full"
                  >
                    <LiquidButton type="button" variant="dark" className="w-full">
                      {isLoggedIn ? "Back to Settings" : "Go to Log in"}
                    </LiquidButton>
                  </Link>
                </motion.div>
              )}
            </AnimatePresence>
          )}
        </div>
      </BackgroundPaths>

      <Footer />
    </div>
  );
}
