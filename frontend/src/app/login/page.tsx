"use client"

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { motion } from "motion/react";
import { useForm } from "react-hook-form";
import Footer from "@/components/Footer";
import BackgroundPaths from "@/components/kokonutui/background-paths";
import Navbar from "@/components/Navbar";
import { Swirling } from "@/components/swirling";
import { Input as HoverInput } from "@/components/ui/hover-input";
import { LiquidButton } from "@/components/ui/liquid-button";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuthStore } from "@/hooks/useZustand";
import { ApiRequestError, loginUser } from "@/lib/api";

interface LoginFormValues {
    usernameOrEmail: string;
    password: string;
}

export default function LoginPage() {
    const router = useRouter();
    const setAuth = useAuthStore((state) => state.setAuth);
    const hasHydrated = useAuthStore((state) => state.hasHydrated);
    const [serverError, setServerError] = useState<string | null>(null);

    const {
        register,
        handleSubmit,
        watch,
        formState: { errors, isSubmitting },
    } = useForm<LoginFormValues>({
        defaultValues: {
            usernameOrEmail: "",
            password: "",
        },
    });

    const usernameOrEmailValue = watch("usernameOrEmail") ?? "";
    const passwordValue = watch("password") ?? "";

    const onSubmit = async (values: LoginFormValues) => {
        setServerError(null);
        try {
            const auth = await loginUser({
                usernameOrEmail: values.usernameOrEmail.trim(),
                password: values.password,
            });
            setAuth(auth);
            router.push("/");
        } catch (err) {
            if (err instanceof ApiRequestError) {
                setServerError(err.message);
            } else {
                setServerError("Could not reach the server. Please try again.");
            }
        }
    };

    return (
        <div className="min-h-screen w-full flex flex-col bg-[#030303] text-white">
            <BackgroundPaths
                id="upperDiv"
                className="min-h-screen w-full flex flex-col items-center justify-start bg-[#030303] text-white relative"
            >
                <Navbar />

            <div className="py-16 px-10 sm:px-24 rounded-full bg-[rgba(135,135,135,0.13)] w-280 max-w-[95vw] min-h-130 my-auto flex flex-col justify-center items-center">
                {!hasHydrated ? (
                    <div className="w-full flex flex-col md:flex-row items-center justify-center gap-10 md:gap-16">
                        <div className="flex flex-col items-center gap-4">
                            <Skeleton className="h-36 w-36 rounded-2xl" />
                            <Skeleton className="h-4 w-44" />
                        </div>
                        <div className="w-full max-w-sm flex flex-col items-center gap-6">
                            <Skeleton className="h-12 w-full rounded-md" />
                            <Skeleton className="h-12 w-full rounded-md" />
                            <Skeleton className="h-12 w-full rounded-full" />
                        </div>
                    </div>
                ) : (
                <motion.div
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
                    className="w-full flex flex-col md:flex-row items-center justify-center gap-10 md:gap-16"
                >
                    <motion.div
                        initial={{ opacity: 0, x: -12 }}
                        animate={{ opacity: 1, x: 0 }}
                        transition={{ duration: 0.35, delay: 0.05, ease: [0.22, 1, 0.36, 1] }}
                        className="flex flex-col items-center gap-3 text-center shrink-0"
                    >
                        <img
                            src="/icons/login.png"
                            alt="Log in"
                            width={144}
                            height={144}
                            className="h-36 w-36 object-contain"
                        />
                        <p className="text-sm text-white/70">
                            No account? <Link href="/signup" className="text-white underline">Sign up</Link>
                        </p>
                    </motion.div>

                    <motion.form
                        initial={{ opacity: 0, x: 12 }}
                        animate={{ opacity: 1, x: 0 }}
                        transition={{ duration: 0.35, delay: 0.08, ease: [0.22, 1, 0.36, 1] }}
                        onSubmit={handleSubmit(onSubmit)}
                        noValidate
                        className="w-full max-w-sm flex flex-col items-center gap-6"
                    >
                        <div className="w-full pt-3">
                            <HoverInput
                                className="w-full"
                                type="text"
                                label="Username or email"
                                value={usernameOrEmailValue}
                                autoComplete="username"
                                {...register("usernameOrEmail", {
                                    required: "Username or email is required.",
                                })}
                            />
                            {errors.usernameOrEmail && (
                                <p role="alert" className="mt-1 text-sm text-red-400">
                                    {errors.usernameOrEmail.message}
                                </p>
                            )}
                        </div>

                        <div className="w-full pt-3">
                            <HoverInput
                                className="w-full"
                                type="password"
                                label="Password"
                                value={passwordValue}
                                autoComplete="current-password"
                                {...register("password", {
                                    required: "Password is required.",
                                })}
                            />
                            {errors.password && (
                                <p role="alert" className="mt-1 text-sm text-red-400">
                                    {errors.password.message}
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

                        {serverError && (
                            <p role="alert" className="text-sm text-red-400">{serverError}</p>
                        )}

                        <LiquidButton
                            type="submit"
                            variant="dark"
                            disabled={isSubmitting || !usernameOrEmailValue.trim() || !passwordValue}
                            className="w-full"
                        >
                            {isSubmitting ? (
                                <>
                                    <Swirling className="size-4 shrink-0" />
                                    Logging in...
                                </>
                            ) : (
                                "Log in"
                            )}
                        </LiquidButton>
                    </motion.form>
                </motion.div>
                )}
            </div>
            </BackgroundPaths>

            <Footer />
        </div>
    );
}
