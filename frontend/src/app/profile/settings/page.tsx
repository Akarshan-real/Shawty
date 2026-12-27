"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { AnimatePresence, motion } from "motion/react";
import { useForm } from "react-hook-form";
import { REGEXP_ONLY_DIGITS } from "input-otp";
import Footer from "@/components/Footer";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";
import { Swirling } from "@/components/swirling";
import { AvatarPicker } from "@/components/ui/avtar-picker";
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
import {
  ApiRequestError,
  changePassword,
  deleteAccount,
  getMe,
  requestAccountDeleteOtp,
  updateProfile,
} from "@/lib/api";
import { DEFAULT_PFP, formatPfpLabel, getPfpSrc, type PFP } from "@/types/Pfp";

interface ProfileFormValues {
  username: string;
  email: string;
}

interface PasswordFormValues {
  currentPassword: string;
  newPassword: string;
}

export default function ProfileSettingsPage() {
  const router = useRouter();
  const user = useAuthStore((state) => state.user);
  const accessToken = useAuthStore((state) => state.accessToken);
  const hasHydrated = useAuthStore((state) => state.hasHydrated);
  const setAuth = useAuthStore((state) => state.setAuth);
  const setUser = useAuthStore((state) => state.setUser);
  const clearAuth = useAuthStore((state) => state.clearAuth);

  const [avatarOpen, setAvatarOpen] = useState(false);
  const [avatarSaving, setAvatarSaving] = useState(false);
  const [avatarStatus, setAvatarStatus] = useState<{
    type: "success" | "error";
    text: string;
  } | null>(null);

  const [editingDetails, setEditingDetails] = useState(false);
  const [editingPassword, setEditingPassword] = useState(false);
  const [settingsLoading, setSettingsLoading] = useState(true);
  const [profileStatus, setProfileStatus] = useState<{
    type: "success" | "error";
    text: string;
  } | null>(null);

  const [passwordStatus, setPasswordStatus] = useState<{
    type: "success" | "error";
    text: string;
  } | null>(null);

  const [deleteOpen, setDeleteOpen] = useState(false);
  const [deleteOtpSent, setDeleteOtpSent] = useState(false);
  const [deleteSendingOtp, setDeleteSendingOtp] = useState(false);
  const [deleteDeleting, setDeleteDeleting] = useState(false);
  const [deleteCooldown, setDeleteCooldown] = useState(0);
  const [deleteOtp, setDeleteOtp] = useState("");
  const [deleteStatus, setDeleteStatus] = useState<{
    type: "success" | "error";
    text: string;
  } | null>(null);

  const {
    register: registerProfile,
    handleSubmit: handleProfileSubmit,
    reset: resetProfileForm,
    watch: watchProfile,
    formState: { errors: profileErrors, isSubmitting: profileSubmitting },
  } = useForm<ProfileFormValues>({
    defaultValues: {
      username: "",
      email: "",
    },
  });

  const {
    register: registerPassword,
    handleSubmit: handlePasswordSubmit,
    reset: resetPasswordForm,
    watch: watchPassword,
    formState: { errors: passwordErrors, isSubmitting: passwordSubmitting },
  } = useForm<PasswordFormValues>({
    defaultValues: {
      currentPassword: "",
      newPassword: "",
    },
  });

  const usernameValue = watchProfile("username") ?? "";
  const emailValue = watchProfile("email") ?? "";
  const currentPasswordValue = watchPassword("currentPassword") ?? "";
  const newPasswordValue = watchPassword("newPassword") ?? "";

  useEffect(() => {
    if (deleteCooldown <= 0) {
      return;
    }
    const timer = setInterval(() => {
      setDeleteCooldown((prev) => Math.max(0, prev - 1));
    }, 1000);
    return () => clearInterval(timer);
  }, [deleteCooldown]);

  useEffect(() => {
    if (!hasHydrated) {
      return;
    }
    if (!accessToken || !user) {
      router.replace("/login");
      return;
    }

    resetProfileForm({
      username: user.username,
      email: user.email,
    });
  }, [hasHydrated, accessToken, user?.username, user?.email, router, resetProfileForm]);

  useEffect(() => {
    if (!hasHydrated || !accessToken) {
      return;
    }

    let cancelled = false;
    setSettingsLoading(true);

    getMe()
      .then((freshUser) => {
        if (cancelled) {
          return;
        }
        setUser(freshUser);
        resetProfileForm({
          username: freshUser.username,
          email: freshUser.email,
        });
      })
      .catch(() => {
        // Keep hydrated user state if refresh fetch fails.
      })
      .finally(() => {
        if (!cancelled) {
          setSettingsLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [hasHydrated, accessToken, setUser, resetProfileForm]);

  const handleSaveAvatar = async (pfp: PFP) => {
    setAvatarSaving(true);
    setAvatarStatus(null);
    try {
      const updatedAuth = await updateProfile({ pfp });
      setAuth(updatedAuth);
      setAvatarOpen(false);
      setAvatarStatus({
        type: "success",
        text: `Avatar updated to ${formatPfpLabel(pfp)}.`,
      });
    } catch (err) {
      setAvatarStatus({
        type: "error",
        text:
          err instanceof ApiRequestError
            ? err.message
            : "Could not update avatar. Please try again.",
      });
    } finally {
      setAvatarSaving(false);
    }
  };

  const onSubmitProfile = async (values: ProfileFormValues) => {
    setProfileStatus(null);
    try {
      const updatedAuth = await updateProfile({
        username: values.username.trim(),
        email: values.email.trim(),
      });
      setAuth(updatedAuth);
      setEditingDetails(false);
      setProfileStatus({
        type: "success",
        text: "Profile details saved.",
      });
    } catch (err) {
      setProfileStatus({
        type: "error",
        text:
          err instanceof ApiRequestError
            ? err.message
            : "Could not update profile details.",
      });
    }
  };

  const onSubmitPassword = async (values: PasswordFormValues) => {
    setPasswordStatus(null);
    try {
      await changePassword({
        currentPassword: values.currentPassword,
        newPassword: values.newPassword,
      });
      resetPasswordForm({ currentPassword: "", newPassword: "" });
      setEditingPassword(false);
      setPasswordStatus({
        type: "success",
        text: "Password updated.",
      });
    } catch (err) {
      setPasswordStatus({
        type: "error",
        text:
          err instanceof ApiRequestError
            ? err.message
            : "Could not update password.",
      });
    }
  };

  const handleSendDeleteOtp = async () => {
    if (deleteSendingOtp || deleteCooldown > 0) {
      return;
    }
    setDeleteSendingOtp(true);
    setDeleteStatus(null);
    try {
      const res = await requestAccountDeleteOtp();
      setDeleteOtpSent(true);
      setDeleteCooldown(res.resendAfterSeconds);
      setDeleteStatus({ type: "success", text: res.message });
    } catch (err) {
      setDeleteStatus({
        type: "error",
        text:
          err instanceof ApiRequestError
            ? err.message
            : "Could not send verification code.",
      });
    } finally {
      setDeleteSendingOtp(false);
    }
  };

  const handleConfirmDeleteAccount = async (e: React.FormEvent) => {
    e.preventDefault();
    if (deleteDeleting || !/^\d{6}$/.test(deleteOtp.trim())) {
      return;
    }
    setDeleteDeleting(true);
    setDeleteStatus(null);
    try {
      await deleteAccount(deleteOtp.trim());
      clearAuth();
      router.replace("/");
    } catch (err) {
      setDeleteStatus({
        type: "error",
        text:
          err instanceof ApiRequestError
            ? err.message
            : "Could not delete account.",
      });
      setDeleteDeleting(false);
    }
  };

  if (!hasHydrated || !accessToken || !user || settingsLoading) {
    return (
      <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
        <BackgroundPaths
          id="upperDiv"
          className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
        >
          <Navbar />
          <main className="w-full max-w-3xl mx-auto px-4 pt-24 pb-16 flex flex-col gap-6">
            <section className="rounded-3xl border border-white/15 bg-[rgba(135,135,135,0.13)] p-6 sm:p-8 flex items-center justify-between gap-6">
              <div className="flex items-center gap-4">
                <Skeleton className="h-16 w-16 rounded-full" />
                <div className="flex flex-col gap-2">
                  <Skeleton className="h-6 w-36" />
                  <Skeleton className="h-4 w-52" />
                </div>
              </div>
              <Skeleton className="h-12 w-36 rounded-full" />
            </section>

            <section className="w-full grid grid-cols-1 md:grid-cols-2 gap-6">
              <div className="min-h-[340px] rounded-3xl border border-white/15 bg-[rgba(135,135,135,0.13)] p-6 flex flex-col justify-between">
                <div className="flex flex-col gap-4">
                  <Skeleton className="h-6 w-36" />
                  <Skeleton className="h-4 w-48" />
                  <Skeleton className="h-10 w-full mt-2" />
                  <Skeleton className="h-10 w-full" />
                </div>
                <Skeleton className="h-12 w-full rounded-full" />
              </div>
              <div className="min-h-[340px] rounded-3xl border border-white/15 bg-[rgba(135,135,135,0.13)] p-6 flex flex-col justify-between">
                <div className="flex flex-col gap-4">
                  <Skeleton className="h-6 w-36" />
                  <Skeleton className="h-4 w-48" />
                  <Skeleton className="h-10 w-full mt-2" />
                </div>
                <Skeleton className="h-12 w-full rounded-full" />
              </div>
            </section>

            <section className="rounded-3xl border border-red-500/25 bg-[rgba(135,135,135,0.1)] p-6 sm:p-8 flex items-center justify-between gap-4">
              <div className="flex flex-col gap-2 flex-1">
                <Skeleton className="h-5 w-28" />
                <Skeleton className="h-4 w-72 max-w-full" />
              </div>
              <Skeleton className="h-12 w-36 rounded-full" />
            </section>
          </main>
        </BackgroundPaths>
        <Footer />
      </div>
    );
  }

  const activePfp = user.pfp ?? DEFAULT_PFP;
  const profileUnchanged =
    usernameValue.trim() === user.username &&
    emailValue.trim().toLowerCase() === user.email.toLowerCase();
  const profileInvalidOrUnchanged =
    !usernameValue.trim() || !emailValue.trim() || profileUnchanged;
  const passwordFieldsEmpty = !currentPasswordValue || !newPasswordValue;

  return (
    <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
      <BackgroundPaths
        id="upperDiv"
        className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
      >
        <Navbar />

      <main className="w-full max-w-3xl mx-auto px-4 pt-24 pb-16 flex flex-col gap-6">
        {/* Identity & Avatar Section */}
        <section className="rounded-3xl border border-white/15 bg-[rgba(135,135,135,0.13)] p-6 sm:p-8 flex flex-col gap-6">
          <div className="flex flex-col gap-6 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-4 min-w-0">
              <div className="h-16 w-16 shrink-0 rounded-full overflow-hidden border-2 border-white/30 bg-black/50">
                <img
                  src={getPfpSrc(activePfp)}
                  alt={user.username}
                  width={64}
                  height={64}
                  className="h-full w-full object-cover"
                />
              </div>

              <div className="flex flex-col gap-1 min-w-0">
                <div className="flex items-center gap-2.5 flex-wrap">
                  <h1 className="text-2xl font-semibold text-white truncate">
                    {user.username}
                  </h1>
                  <span className="rounded-full border border-white/20 bg-white/10 px-2.5 py-0.5 text-xs uppercase tracking-wider text-white/80">
                    {user.role}
                  </span>
                </div>
                <p className="text-sm text-white/70 truncate">{user.email}</p>
              </div>
            </div>

            <LiquidButton
              type="button"
              variant="dark"
              onClick={() => {
                setAvatarStatus(null);
                setAvatarOpen((prev) => !prev);
              }}
              aria-expanded={avatarOpen}
              className="whitespace-nowrap shrink-0"
            >
              {avatarOpen ? "Hide Avatars" : "Change Avatar"}
            </LiquidButton>
          </div>

          {avatarStatus && (
            <p
              role={avatarStatus.type === "error" ? "alert" : "status"}
              className={`text-sm ${
                avatarStatus.type === "error" ? "text-red-400" : "text-emerald-400"
              }`}
            >
              {avatarStatus.text}
            </p>
          )}

          <AnimatePresence initial={false}>
            {avatarOpen && (
              <motion.div
                initial={{ opacity: 0, height: 0 }}
                animate={{ opacity: 1, height: "auto" }}
                exit={{ opacity: 0, height: 0 }}
                transition={{ duration: 0.3, ease: "easeInOut" }}
                className="overflow-hidden"
              >
                <AvatarPicker
                  value={activePfp}
                  username={user.username}
                  saving={avatarSaving}
                  onSave={handleSaveAvatar}
                />
              </motion.div>
            )}
          </AnimatePresence>
        </section>

        {/* Account Details & Password Forms */}
        <section className="w-full grid grid-cols-1 md:grid-cols-2 gap-6">
          {/* Account Details */}
          <div className="min-h-[340px] rounded-3xl border border-white/15 bg-[rgba(135,135,135,0.13)] p-6 flex flex-col gap-5">
            <div>
              <h2 className="text-lg font-semibold text-white">Account Details</h2>
              <p className="text-xs text-white/60">
                Your public username and email address.
              </p>
            </div>

            <AnimatePresence mode="wait" initial={false}>
              {!editingDetails ? (
                <motion.div
                  key="details-view"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -6 }}
                  transition={{ duration: 0.3, ease: "easeInOut" }}
                  className="flex flex-col gap-4 flex-1"
                >
                  <div className="flex flex-col gap-3 text-sm">
                    <div>
                      <span className="text-xs text-white/50 block">Username</span>
                      <span className="text-white font-medium break-all">
                        {user.username}
                      </span>
                    </div>
                    <div>
                      <span className="text-xs text-white/50 block">Email</span>
                      <span className="text-white font-medium break-all">
                        {user.email}
                      </span>
                    </div>
                  </div>

                  {profileStatus && (
                    <p
                      role={profileStatus.type === "error" ? "alert" : "status"}
                      className={`text-sm ${
                        profileStatus.type === "error"
                          ? "text-red-400"
                          : "text-emerald-400"
                      }`}
                    >
                      {profileStatus.text}
                    </p>
                  )}

                  <div className="mt-auto pt-2">
                    <LiquidButton
                      type="button"
                      variant="dark"
                      onClick={() => {
                        setProfileStatus(null);
                        resetProfileForm({
                          username: user.username,
                          email: user.email,
                        });
                        setEditingDetails(true);
                      }}
                      className="w-full whitespace-nowrap"
                    >
                      Change Details
                    </LiquidButton>
                  </div>
                </motion.div>
              ) : (
                <motion.form
                  key="details-edit"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -6 }}
                  transition={{ duration: 0.3, ease: "easeInOut" }}
                  onSubmit={handleProfileSubmit(onSubmitProfile)}
                  noValidate
                  className="flex flex-col gap-4 flex-1"
                >
                  <div className="pt-2">
                    <HoverInput
                      className="w-full"
                      type="text"
                      label="Username (4-64 chars)"
                      value={usernameValue}
                      autoComplete="username"
                      {...registerProfile("username", {
                        required: "Username is required.",
                        minLength: {
                          value: 4,
                          message: "Username must be at least 4 characters.",
                        },
                        maxLength: {
                          value: 64,
                          message: "Username must be at most 64 characters.",
                        },
                      })}
                    />
                    {profileErrors.username && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {profileErrors.username.message}
                      </p>
                    )}
                  </div>

                  <div className="pt-2">
                    <HoverInput
                      className="w-full"
                      type="email"
                      label="Email"
                      value={emailValue}
                      autoComplete="email"
                      {...registerProfile("email", {
                        required: "Email is required.",
                        maxLength: {
                          value: 255,
                          message: "Email must be at most 255 characters.",
                        },
                      })}
                    />
                    {profileErrors.email && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {profileErrors.email.message}
                      </p>
                    )}
                  </div>

                  {profileStatus && (
                    <p
                      role={profileStatus.type === "error" ? "alert" : "status"}
                      className={`text-sm ${
                        profileStatus.type === "error"
                          ? "text-red-400"
                          : "text-emerald-400"
                      }`}
                    >
                      {profileStatus.text}
                    </p>
                  )}

                  <div className="mt-auto pt-2 flex items-center gap-2">
                    <LiquidButton
                      type="submit"
                      variant="dark"
                      disabled={profileSubmitting || profileInvalidOrUnchanged}
                      className="flex-1 whitespace-nowrap"
                    >
                      {profileSubmitting ? (
                        <>
                          <Swirling className="size-4 shrink-0" />
                          Saving...
                        </>
                      ) : (
                        "Save Profile"
                      )}
                    </LiquidButton>

                    <LiquidButton
                      type="button"
                      variant="dark"
                      fillColor="#030303"
                      textColor="#111111"
                      activeTextColor="#ffffff"
                      borderColor="#ffffff"
                      disabled={profileSubmitting}
                      onClick={() => {
                        setEditingDetails(false);
                        setProfileStatus(null);
                        resetProfileForm({
                          username: user.username,
                          email: user.email,
                        });
                      }}
                      className="bg-white px-5 shrink-0"
                    >
                      Cancel
                    </LiquidButton>
                  </div>
                </motion.form>
              )}
            </AnimatePresence>
          </div>

          {/* Change Password */}
          <div className="min-h-[340px] rounded-3xl border border-white/15 bg-[rgba(135,135,135,0.13)] p-6 flex flex-col gap-5">
            <div>
              <h2 className="text-lg font-semibold text-white">Change Password</h2>
              <p className="text-xs text-white/60">
                Verify your current password to set a new one.
              </p>
            </div>

            <AnimatePresence mode="wait" initial={false}>
              {!editingPassword ? (
                <motion.div
                  key="password-view"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -6 }}
                  transition={{ duration: 0.3, ease: "easeInOut" }}
                  className="flex flex-col gap-4 flex-1"
                >
                  <p className="text-sm text-white/65">
                    Password is hidden. Click below to update it.
                  </p>

                  <Link
                    href="/change-password"
                    className="text-xs text-white/65 hover:text-white underline w-fit"
                  >
                    Forgot password?
                  </Link>

                  {passwordStatus && (
                    <p
                      role={passwordStatus.type === "error" ? "alert" : "status"}
                      className={`text-sm ${
                        passwordStatus.type === "error"
                          ? "text-red-400"
                          : "text-emerald-400"
                      }`}
                    >
                      {passwordStatus.text}
                    </p>
                  )}

                  <div className="mt-auto pt-2">
                    <LiquidButton
                      type="button"
                      variant="dark"
                      onClick={() => {
                        setPasswordStatus(null);
                        resetPasswordForm({ currentPassword: "", newPassword: "" });
                        setEditingPassword(true);
                      }}
                      className="w-full whitespace-nowrap"
                    >
                      Change Password
                    </LiquidButton>
                  </div>
                </motion.div>
              ) : (
                <motion.form
                  key="password-edit"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -6 }}
                  transition={{ duration: 0.3, ease: "easeInOut" }}
                  onSubmit={handlePasswordSubmit(onSubmitPassword)}
                  noValidate
                  className="flex flex-col gap-4 flex-1"
                >
                  <div className="pt-2">
                    <HoverInput
                      className="w-full"
                      type="password"
                      label="Current Password"
                      value={currentPasswordValue}
                      autoComplete="current-password"
                      {...registerPassword("currentPassword", {
                        required: "Current password is required.",
                      })}
                    />
                    {passwordErrors.currentPassword && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {passwordErrors.currentPassword.message}
                      </p>
                    )}
                  </div>

                  <div className="pt-2">
                    <HoverInput
                      className="w-full"
                      type="password"
                      label="New Password (6-16 chars)"
                      value={newPasswordValue}
                      autoComplete="new-password"
                      {...registerPassword("newPassword", {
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
                    {passwordErrors.newPassword && (
                      <p role="alert" className="mt-1 text-xs text-red-400">
                        {passwordErrors.newPassword.message}
                      </p>
                    )}
                    <div className="mt-2 flex justify-end">
                      <Link
                        href="/change-password"
                        className="text-xs text-white/65 hover:text-white underline"
                      >
                        Forgot password?
                      </Link>
                    </div>
                  </div>

                  {passwordStatus && (
                    <p
                      role={passwordStatus.type === "error" ? "alert" : "status"}
                      className={`text-sm ${
                        passwordStatus.type === "error"
                          ? "text-red-400"
                          : "text-emerald-400"
                      }`}
                    >
                      {passwordStatus.text}
                    </p>
                  )}

                  <div className="mt-auto pt-2 flex items-center gap-2">
                    <LiquidButton
                      type="submit"
                      variant="dark"
                      disabled={passwordSubmitting || passwordFieldsEmpty}
                      className="flex-1 whitespace-nowrap"
                    >
                      {passwordSubmitting ? (
                        <>
                          <Swirling className="size-4 shrink-0" />
                          Updating...
                        </>
                      ) : (
                        "Update Password"
                      )}
                    </LiquidButton>

                    <LiquidButton
                      type="button"
                      variant="dark"
                      fillColor="#030303"
                      textColor="#111111"
                      activeTextColor="#ffffff"
                      borderColor="#ffffff"
                      disabled={passwordSubmitting}
                      onClick={() => {
                        setEditingPassword(false);
                        setPasswordStatus(null);
                        resetPasswordForm({ currentPassword: "", newPassword: "" });
                      }}
                      className="bg-white px-5 shrink-0"
                    >
                      Cancel
                    </LiquidButton>
                  </div>
                </motion.form>
              )}
            </AnimatePresence>
          </div>
        </section>

        {/* Danger Zone — OTP-verified Account Deletion */}
        <section className="rounded-3xl border border-red-500/25 bg-[rgba(135,135,135,0.1)] p-6 sm:p-8 flex flex-col gap-5">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h2 className="text-lg font-semibold text-red-300">Danger Zone</h2>
              <p className="text-sm text-white/60">
                Permanently delete your account via email OTP verification. Your shortened links stay active anonymously.
              </p>
            </div>

            {!deleteOpen ? (
              <LiquidButton
                type="button"
                variant="destructive"
                onClick={() => {
                  setDeleteStatus(null);
                  setDeleteOtp("");
                  setDeleteOpen(true);
                }}
                className="shrink-0 whitespace-nowrap"
              >
                Delete Account
              </LiquidButton>
            ) : (
              <LiquidButton
                type="button"
                variant="dark"
                fillColor="#030303"
                textColor="#111111"
                activeTextColor="#ffffff"
                borderColor="#ffffff"
                disabled={deleteDeleting}
                onClick={() => {
                  setDeleteOpen(false);
                  setDeleteStatus(null);
                  setDeleteOtp("");
                }}
                className="bg-white px-5 shrink-0"
              >
                Cancel
              </LiquidButton>
            )}
          </div>

          <AnimatePresence initial={false}>
            {deleteOpen && (
              <motion.form
                initial={{ opacity: 0, height: 0 }}
                animate={{ opacity: 1, height: "auto" }}
                exit={{ opacity: 0, height: 0 }}
                transition={{ duration: 0.3, ease: "easeInOut" }}
                onSubmit={handleConfirmDeleteAccount}
                className="overflow-hidden border-t border-red-500/20 pt-5 flex flex-col gap-4"
              >
                <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
                  <div className="flex flex-col gap-2">
                    <span className="text-xs text-white/60">
                      Enter 6-digit OTP
                    </span>
                    <InputOTP
                      maxLength={6}
                      pattern={REGEXP_ONLY_DIGITS}
                      value={deleteOtp}
                      onChange={setDeleteOtp}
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
                  </div>

                  <div className="flex flex-wrap items-center gap-3 shrink-0">
                    <LiquidButton
                      type="button"
                      size="sm"
                      variant="dark"
                      disabled={deleteSendingOtp || deleteCooldown > 0 || deleteDeleting}
                      onClick={handleSendDeleteOtp}
                      className="whitespace-nowrap"
                    >
                      {deleteSendingOtp ? (
                        <>
                          <Swirling className="size-3.5 shrink-0" />
                          Sending...
                        </>
                      ) : deleteCooldown > 0 ? (
                        `Resend in ${deleteCooldown}s`
                      ) : deleteOtpSent ? (
                        "Resend OTP"
                      ) : (
                        "Send OTP"
                      )}
                    </LiquidButton>

                    <LiquidButton
                      type="submit"
                      size="sm"
                      variant="destructive"
                      disabled={deleteDeleting || !/^\d{6}$/.test(deleteOtp.trim())}
                      className="whitespace-nowrap"
                    >
                      {deleteDeleting ? (
                        <>
                          <Swirling className="size-3.5 shrink-0" />
                          Deleting...
                        </>
                      ) : (
                        "Confirm Delete"
                      )}
                    </LiquidButton>
                  </div>
                </div>

                {deleteStatus && (
                  <p
                    role={deleteStatus.type === "error" ? "alert" : "status"}
                    className={`text-sm ${
                      deleteStatus.type === "error"
                        ? "text-red-400"
                        : "text-emerald-400"
                    }`}
                  >
                    {deleteStatus.text}
                  </p>
                )}
              </motion.form>
            )}
          </AnimatePresence>
        </section>
      </main>
      </BackgroundPaths>

      <Footer />
    </div>
  );
}
