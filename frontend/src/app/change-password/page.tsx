"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { AnimatePresence, motion } from "motion/react";
import { Controller, useForm } from "react-hook-form";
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
import { useAuthStore } from "@/hooks/useZustand";
import { ApiRequestError, forgotPassword, resetPassword } from "@/lib/api";

interface EmailFormValues {
  email: string;
}

interface ResetFormValues {
  otp: string;
  newPassword: string;
}

export default function ChangePasswordPage() {
  const user = useAuthStore((state) => state.user);
  const accessToken = useAuthStore((state) => state.accessToken);
  const hasHydrated = useAuthStore((state) => state.hasHydrated);

  const [step, setStep] = useState<"email" | "verify" | "done">("email");
  const [targetEmail, setTargetEmail] = useState("");
  const [resendCooldown, setResendCooldown] = useState(0);
  const [resending, setResending] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const [infoMessage, setInfoMessage] = useState<string | null>(null);

  const {
    register: registerEmail,
    handleSubmit: handleEmailSubmit,
    setValue: setEmailValue,
    watch: watchEmail,
    formState: { errors: emailErrors, isSubmitting: emailSubmitting },
  } = useForm<EmailFormValues>({
    defaultValues: { email: "" },
  });

  const {
    control: resetControl,
    register: registerReset,
    handleSubmit: handleResetSubmit,
    reset: resetVerifyForm,
    watch: watchReset,
    formState: { errors: resetErrors, isSubmitting: resetSubmitting },
  } = useForm<ResetFormValues>({
    defaultValues: { otp: "", newPassword: "" },
  });

  const emailValue = watchEmail("email") ?? "";
  const otpValue = watchReset("otp") ?? "";
  const newPasswordValue = watchReset("newPassword") ?? "";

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
    setServerError(null);
    setInfoMessage(null);
    const trimmedEmail = values.email.trim();
    try {
      const res = await forgotPassword(trimmedEmail);
      setTargetEmail(trimmedEmail);
      setResendCooldown(res.resendAfterSeconds);
      setInfoMessage(res.message);
      resetVerifyForm({ otp: "", newPassword: "" });
      setStep("verify");
    } catch (err) {
      setServerError(
        err instanceof ApiRequestError
          ? err.message
          : "Could not send verification code.",
      );
    }
  };

  const handleResend = async () => {
    if (!targetEmail || resendCooldown > 0 || resending) {
      return;
    }
    setResending(true);
    setServerError(null);
    setInfoMessage(null);
    try {
      const res = await forgotPassword(targetEmail);
      setResendCooldown(res.resendAfterSeconds);
      setInfoMessage("Verification code re-sent.");
    } catch (err) {
      setServerError(
        err instanceof ApiRequestError
          ? err.message
          : "Could not resend verification code.",
      );
    } finally {
      setResending(false);
    }
  };

  const onSubmitReset = async (values: ResetFormValues) => {
    setServerError(null);
    setInfoMessage(null);
    try {
      await resetPassword({
        email: targetEmail,
        otp: values.otp.trim(),
        newPassword: values.newPassword,
      });
      setStep("done");
    } catch (err) {
      setServerError(
        err instanceof ApiRequestError
          ? err.message
          : "Could not reset password.",
      );
    }
  };

  const isLoggedIn = hasHydrated && Boolean(user && accessToken);

  return (
    <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
      <BackgroundPaths
        id="upperDiv"
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
      >
        <Navbar />

        <div className="py-16 px-10 sm:px-24 rounded-full bg-[rgba(135,135,135,0.13)] w-280 max-w-[95vw] min-h-130 my-auto flex flex-col justify-center items-center">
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
                      {...registerEmail("email", {
                        required: "Email is required.",
                        maxLength: {
                          value: 255,
                          message: "Email must be at most 255 characters.",
                        },
                      })}
                    />
                    {emailErrors.email && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {emailErrors.email.message}
                      </p>
                    )}
                  </div>

                  {serverError && (
                    <p role="alert" className="text-sm text-red-400 text-center">
                      {serverError}
                    </p>
                  )}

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
                <motion.form
                  key="step-verify"
                  initial={{ opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -8 }}
                  transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
                  onSubmit={handleResetSubmit(onSubmitReset)}
                  noValidate
                  className="w-full max-w-sm flex flex-col items-center gap-5"
                >
                  <div className="text-center">
                    <h1 className="text-3xl sm:text-4xl font-semibold">
                      Enter Code
                    </h1>
                    <p className="mt-2 text-xs text-white/60 break-all">
                      Sent to {targetEmail}
                    </p>
                  </div>

                  {infoMessage && (
                    <p role="status" className="text-xs text-emerald-400 text-center">
                      {infoMessage}
                    </p>
                  )}

                  <div className="w-full flex flex-col items-center gap-2 pt-1">
                    <span className="text-xs text-white/60">
                      6-digit verification code
                    </span>
                    <Controller
                      control={resetControl}
                      name="otp"
                      rules={{
                        required: "Verification code is required.",
                        pattern: {
                          value: /^\d{6}$/,
                          message: "Enter the 6-digit verification code.",
                        },
                      }}
                      render={({ field }) => (
                        <InputOTP
                          maxLength={6}
                          pattern={REGEXP_ONLY_DIGITS}
                          value={field.value}
                          onChange={field.onChange}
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
                      )}
                    />
                    {resetErrors.otp && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {resetErrors.otp.message}
                      </p>
                    )}
                  </div>

                  <div className="w-full pt-2">
                    <HoverInput
                      className="w-full"
                      type="password"
                      label="New Password (6-16 chars)"
                      value={newPasswordValue}
                      autoComplete="new-password"
                      {...registerReset("newPassword", {
                        required: "New password is required.",
                        minLength: {
                          value: 6,
                          message: "Password must be at least 6 characters.",
                        },
                        maxLength: {
                          value: 16,
                          message: "Password must be at most 16 characters.",
                        },
                      })}
                    />
                    {resetErrors.newPassword && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {resetErrors.newPassword.message}
                      </p>
                    )}
                  </div>

                  {serverError && (
                    <p role="alert" className="text-sm text-red-400 text-center">
                      {serverError}
                    </p>
                  )}

                  <LiquidButton
                    type="submit"
                    variant="dark"
                    disabled={
                      resetSubmitting || !otpValue.trim() || !newPasswordValue
                    }
                    className="w-full"
                  >
                    {resetSubmitting ? (
                      <>
                        <Swirling className="size-4 shrink-0" />
                        Resetting...
                      </>
                    ) : (
                      "Save Password"
                    )}
                  </LiquidButton>

                  <div className="flex items-center gap-4 text-xs text-white/65">
                    <button
                      type="button"
                      disabled={resendCooldown > 0 || resending}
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
                      onClick={() => {
                        setServerError(null);
                        setInfoMessage(null);
                        setStep("email");
                      }}
                      className="hover:text-white underline cursor-pointer"
                    >
                      Use another email
                    </button>
                  </div>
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
