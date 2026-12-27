"use client"

import { useState, type ReactNode } from "react";
import { AnimatePresence, motion } from "motion/react";
import { useForm } from "react-hook-form";
import { Input as HoverInput } from "./ui/hover-input";
import { LiquidButton } from "./ui/liquid-button";
import { CopyCode } from "./ui/text-copy";
import { Swirling } from "./swirling";

export interface ShortenFormValues {
    longUrl: string;
}

interface FormProps {
    onSubmitUrl?: (longUrl: string) => Promise<void> | void;
    resultUrl?: string | null;
    onReset?: () => void;
    className?: string;
    header?: ReactNode;
    footer?: ReactNode;
}

const Form = ({
    onSubmitUrl,
    resultUrl = null,
    onReset,
    className = "",
    header,
    footer,
}: FormProps) => {
    const {
        register,
        handleSubmit,
        reset,
        watch,
        formState: { errors, isSubmitting },
    } = useForm<ShortenFormValues>({
        defaultValues: {
            longUrl: "",
        },
    });

    const [isInputFocused, setIsInputFocused] = useState(false);
    const longUrlValue = watch("longUrl") ?? "";
    const isLabelRaised = isInputFocused || longUrlValue.length > 0;
    const hasResult = Boolean(resultUrl);

    const longUrlField = register("longUrl", {
        required: "URL is required.",
        validate: (value) => {
            const trimmed = value.trim();
            if (trimmed.length < 4 || trimmed.length > 2000) {
                return "URL must be between 4 and 2000 characters.";
            }
            try {
                const parsed = new URL(trimmed);
                if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
                    return "URL must be an absolute http or https URL.";
                }
                return true;
            } catch {
                return "URL is not valid.";
            }
        },
    });

    const onSubmit = async (values: ShortenFormValues) => {
        const trimmed = values.longUrl.trim();
        if (onSubmitUrl) {
            await onSubmitUrl(trimmed);
        }
        reset();
    };

    const handleGenerateNew = () => {
        setIsInputFocused(false);
        reset();
        onReset?.();
    };

    return (
        <form
            onSubmit={handleSubmit(onSubmit)}
            noValidate
            className={`grid grid-rows-[1fr_auto_1fr] items-center justify-items-center gap-8 ${className}`}
        >
            <div className="relative z-10 self-end flex flex-col items-center">
                {header}
            </div>

            <div className="relative w-full max-w-md rounded-full shadow-[0_0_0_9999px_rgba(135,135,135,0.13)]">
                <AnimatePresence mode="wait" initial={false}>
                    {hasResult ? (
                        <motion.div
                            key="result"
                            initial={{ opacity: 0, scale: 0.96, filter: "blur(6px)" }}
                            animate={{ opacity: 1, scale: 1, filter: "blur(0px)" }}
                            exit={{ opacity: 0, scale: 0.96, filter: "blur(6px)" }}
                            transition={{ duration: 0.22, ease: "easeInOut" }}
                            className="relative z-10 w-full"
                        >
                            <CopyCode value={resultUrl!} copiedLabel="Link Copied!" className="w-full" />
                        </motion.div>
                    ) : (
                        <motion.div
                            key="input"
                            id="seeThroughDiv"
                            initial={{ opacity: 0, scale: 0.96, filter: "blur(6px)" }}
                            animate={{ opacity: 1, scale: 1, filter: "blur(0px)" }}
                            exit={{ opacity: 0, scale: 0.96, filter: "blur(6px)" }}
                            transition={{ duration: 0.22, ease: "easeInOut" }}
                            className={`relative w-full rounded-full px-10 outline-none transition-[padding,background-color] duration-300 ease-out ${
                                isLabelRaised ? "pt-9 pb-5 bg-[rgba(135,135,135,0.13)]" : "py-5 bg-transparent"
                            }`}
                        >
                            <HoverInput
                                className="w-full"
                                label="Enter your url..."
                                value={longUrlValue}
                                {...longUrlField}
                                onFocus={() => setIsInputFocused(true)}
                                onBlur={(e) => {
                                    setIsInputFocused(false);
                                    longUrlField.onBlur(e);
                                }}
                            />
                        </motion.div>
                    )}
                </AnimatePresence>
            </div>

            <div className="relative z-10 self-start w-full max-w-md flex flex-col items-center gap-4">
                {!hasResult && errors.longUrl && (
                    <p role="alert">{errors.longUrl.message}</p>
                )}

                {hasResult ? (
                    <LiquidButton
                        key="generate-new-btn"
                        type="button"
                        variant="dark"
                        onClick={handleGenerateNew}
                        className="w-full"
                    >
                        Generate New
                    </LiquidButton>
                ) : (
                    <div className="w-full flex items-center gap-3">
                        <LiquidButton
                            key="generate-btn"
                            type="submit"
                            variant="dark"
                            disabled={isSubmitting || !longUrlValue.trim()}
                            className="flex-1"
                        >
                            {isSubmitting ? (
                                <>
                                    <Swirling className="size-4 shrink-0" />
                                    Generating...
                                </>
                            ) : (
                                "Generate"
                            )}
                        </LiquidButton>

                        <LiquidButton
                            key="clear-btn"
                            type="button"
                            variant="dark"
                            fillColor="#030303"
                            textColor="#111111"
                            activeTextColor="#ffffff"
                            borderColor="#ffffff"
                            disabled={isSubmitting || longUrlValue.length === 0}
                            onClick={handleGenerateNew}
                            className="bg-white px-5 shrink-0"
                        >
                            Clear
                        </LiquidButton>
                    </div>
                )}

                {footer}
            </div>
        </form>
    );
};

export default Form;
