import { z } from "zod";
import { PFP_OPTIONS } from "@/types/Pfp";

const emailFieldSchema = z
  .string()
  .trim()
  .min(1, "Email is required.")
  .max(255, "Email must be at most 255 characters.")
  .email("Please enter a valid email address.");

const usernameFieldSchema = z
  .string()
  .trim()
  .min(4, "Username must be at least 4 characters.")
  .max(64, "Username must be at most 64 characters.");

const newPasswordFieldSchema = z
  .string()
  .min(6, "Password must be at least 6 characters.")
  .max(16, "Password must be at most 16 characters.");

export const otpSchema = z
  .string()
  .trim()
  .regex(/^\d{6}$/, "Please enter the 6-digit verification code.");

export const shortenLinkSchema = z.object({
  longUrl: z
    .string()
    .trim()
    .min(1, "URL is required.")
    .min(4, "URL must be between 4 and 2000 characters.")
    .max(2000, "URL must be between 4 and 2000 characters.")
    .refine(
      (value) => {
        try {
          const parsed = new URL(value);
          return parsed.protocol === "http:" || parsed.protocol === "https:";
        } catch {
          return false;
        }
      },
      { message: "URL must be an absolute http or https URL." },
    ),
});

export const loginSchema = z.object({
  usernameOrEmail: z
    .string()
    .trim()
    .min(1, "Username or email is required.")
    .max(255, "Username or email must be at most 255 characters."),
  password: z.string().min(1, "Password is required."),
});

export const registerSchema = z.object({
  username: usernameFieldSchema,
  email: emailFieldSchema,
  password: newPasswordFieldSchema,
});

export const forgotPasswordSchema = z.object({
  email: emailFieldSchema,
});

export const newPasswordFormSchema = z.object({
  newPassword: newPasswordFieldSchema,
});

export const verifyResetOtpPayloadSchema = z.object({
  email: emailFieldSchema,
  otp: otpSchema,
});

export const resetPasswordFormSchema = z.object({
  otp: otpSchema,
  newPassword: newPasswordFieldSchema,
});

export const resetPasswordPayloadSchema = z.object({
  email: emailFieldSchema,
  otp: otpSchema,
  newPassword: newPasswordFieldSchema,
});

export const profileFormSchema = z.object({
  username: usernameFieldSchema,
  email: emailFieldSchema,
});

export const updateProfilePayloadSchema = z
  .object({
    username: usernameFieldSchema.optional(),
    email: emailFieldSchema.optional(),
    pfp: z.enum(PFP_OPTIONS).optional(),
  })
  .refine(
    (data) =>
      data.username !== undefined ||
      data.email !== undefined ||
      data.pfp !== undefined,
    { message: "At least one profile field must be provided." },
  );

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, "Current password is required."),
    newPassword: newPasswordFieldSchema,
  })
  .refine((data) => data.currentPassword !== data.newPassword, {
    message: "New password must be different from your current password.",
    path: ["newPassword"],
  });

export const deleteAccountSchema = z.object({
  otp: otpSchema,
});

export const shortCodeSchema = z
  .string()
  .trim()
  .regex(/^[0-9A-Za-z]{4}$/, "Invalid short code.");

export const logLimitSchema = z
  .number()
  .int("Limit must be a whole number.")
  .min(1, "Limit must be at least 1.")
  .max(5000, "Limit must be at most 5000.");

export const logFileNameSchema = z.enum([
  "shawty.log",
  "shawty.1.log",
  "shawty.2.log",
]);
