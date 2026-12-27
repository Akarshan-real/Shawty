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
import { ApiRequestError, registerUser } from "@/lib/api";

interface SignupFormValues {
    username: string;
    email: string;
    password: string;
}

export default function SignupPage() {
    const router = useRouter();
    const setAuth = useAuthStore((state) => state.setAuth);
    const hasHydrated = useAuthStore((state) => state.hasHydrated);
    const [serverError, setServerError] = useState<string | null>(null);

    const {
        register,
        handleSubmit,
        watch,
        formState: { errors, isSubmitting },
    } = useForm<SignupFormValues>({
        defaultValues: {
            username: "",
            email: "",
            password: "",
        },
    });

    const usernameValue = watch("username") ?? "";
    const emailValue = watch("email") ?? "";
    const passwordValue = watch("password") ?? "";

    const onSubmit = async (values: SignupFormValues) => {
        setServerError(null);
        try {
            const auth = await registerUser({
                username: values.username.trim(),
                email: values.email.trim(),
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
                        <div className="w-full max-w-sm flex flex-col items-center gap-6">
                            <Skeleton className="h-12 w-full rounded-md" />
                            <Skeleton className="h-12 w-full rounded-md" />
                            <Skeleton className="h-12 w-full rounded-md" />
                            <Skeleton className="h-12 w-full rounded-full" />
                        </div>
                        <div className="flex flex-col items-center gap-4">
                            <Skeleton className="h-36 w-36 rounded-2xl" />
                            <Skeleton className="h-4 w-52" />
                        </div>
                    </div>
                ) : (
                <motion.div
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
                    className="w-full flex flex-col md:flex-row items-center justify-center gap-10 md:gap-16"
                >
                    <motion.form
                        initial={{ opacity: 0, x: -12 }}
                        animate={{ opacity: 1, x: 0 }}
                        transition={{ duration: 0.35, delay: 0.05, ease: [0.22, 1, 0.36, 1] }}
                        onSubmit={handleSubmit(onSubmit)}
                        noValidate
                        className="w-full max-w-sm flex flex-col items-center gap-6"
                    >
                        <div className="w-full pt-3">
                            <HoverInput
                                className="w-full"
                                type="text"
                                label="Username (4-64 chars)"
                                value={usernameValue}
                                autoComplete="username"
                                {...register("username", {
                                    required: "Username is required.",
                                    minLength: { value: 4, message: "Username must be at least 4 characters." },
                                    maxLength: { value: 64, message: "Username must be at most 64 characters." },
                                })}
                            />
                            {errors.username && (
                                <p role="alert" className="mt-1 text-sm text-red-400">
                                    {errors.username.message}
                                </p>
                            )}
                        </div>

                        <div className="w-full pt-3">
                            <HoverInput
                                className="w-full"
                                type="email"
                                label="Email"
                                value={emailValue}
                                autoComplete="email"
                                {...register("email", {
                                    required: "Email is required.",
                                    maxLength: { value: 255, message: "Email must be at most 255 characters." },
                                })}
                            />
                            {errors.email && (
                                <p role="alert" className="mt-1 text-sm text-red-400">
                                    {errors.email.message}
                                </p>
                            )}
                        </div>

                        <div className="w-full pt-3">
                            <HoverInput
                                className="w-full"
                                type="password"
                                label="Password (6-16 chars)"
                                value={passwordValue}
                                autoComplete="new-password"
                                {...register("password", {
                                    required: "Password is required.",
                                    minLength: { value: 6, message: "Password must be at least 6 characters." },
                                    maxLength: { value: 16, message: "Password must be at most 16 characters." },
                                })}
                            />
                            {errors.password && (
                                <p role="alert" className="mt-1 text-sm text-red-400">
                                    {errors.password.message}
                                </p>
                            )}
                        </div>

                        {serverError && (
                            <p role="alert" className="text-sm text-red-400">{serverError}</p>
                        )}

                        <LiquidButton
                            type="submit"
                            variant="dark"
                            disabled={isSubmitting || !usernameValue.trim() || !emailValue.trim() || !passwordValue}
                            className="w-full"
                        >
                            {isSubmitting ? (
                                <>
                                    <Swirling className="size-4 shrink-0" />
                                    Creating account...
                                </>
                            ) : (
                                "Sign Up"
                            )}
                        </LiquidButton>
                    </motion.form>

                    <motion.div
                        initial={{ opacity: 0, x: 12 }}
                        animate={{ opacity: 1, x: 0 }}
                        transition={{ duration: 0.35, delay: 0.08, ease: [0.22, 1, 0.36, 1] }}
                        className="flex flex-col items-center gap-3 text-center shrink-0"
                    >
                        <img
                            src="/icons/signup.png"
                            alt="Sign Up"
                            width={144}
                            height={144}
                            className="h-36 w-36 object-contain"
                        />
                        <p className="text-sm text-white/70">
                            Already have an account? <Link href="/login" className="text-white underline">Log in</Link>
                        </p>
                    </motion.div>
                </motion.div>
                )}
            </div>
            </BackgroundPaths>

            <Footer />
        </div>
    );
}
