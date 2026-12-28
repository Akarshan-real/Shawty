"use client";

import type { z } from "zod";
import { api, ApiRequestError, type ApiErrorBody } from "@/hooks/useAxios";
import { useAuthStore, type AuthResponsePayload, type UserInfo } from "@/hooks/useZustand";
import {
  changePasswordSchema,
  deleteAccountSchema,
  forgotPasswordSchema,
  logFileNameSchema,
  loginSchema,
  logLimitSchema,
  registerSchema,
  resetPasswordPayloadSchema,
  shortCodeSchema,
  shortenLinkSchema,
  updateProfilePayloadSchema,
  verifyResetOtpPayloadSchema,
} from "@/lib/schemas";
import type { PFP } from "@/types/Pfp";

export { ApiRequestError, type ApiErrorBody };

function parseOrThrow<T>(schema: z.ZodType<T>, input: unknown): T {
  const result = schema.safeParse(input);
  if (!result.success) {
    const message = result.error.issues[0]?.message ?? "Invalid input.";
    throw new ApiRequestError({
      status: 400,
      error: "Bad Request",
      message,
    });
  }
  return result.data;
}

export interface LinkResponse {
  id: number;
  shortCode: string;
  shortUrl: string;
  longUrl: string;
  userId: number | null;
  createdAt: string;
  expiresAt: string | null;
}

export async function registerUser(input: {
  username: string;
  email: string;
  password: string;
}): Promise<AuthResponsePayload> {
  const parsed = parseOrThrow(registerSchema, input);
  const { data } = await api.post<AuthResponsePayload>("/api/users/register", parsed, {
    skipAuth: true,
  });
  return data;
}

export async function loginUser(input: {
  usernameOrEmail: string;
  password: string;
}): Promise<AuthResponsePayload> {
  const parsed = parseOrThrow(loginSchema, input);
  const { data } = await api.post<AuthResponsePayload>("/api/users/login", parsed, {
    skipAuth: true,
  });

  return data;
}

export async function shortenLink(longUrl: string): Promise<LinkResponse> {
  const parsed = parseOrThrow(shortenLinkSchema, { longUrl });
  const isAuthenticated = Boolean(useAuthStore.getState().accessToken);
  const path = isAuthenticated ? "/api/me/links" : "/api/links";

  const { data } = await api.post<LinkResponse>(
    path,
    parsed,
    { skipAuth: !isAuthenticated },
  );

  return data;
}

export async function listMyLinks(): Promise<LinkResponse[]> {
  const { data } = await api.get<LinkResponse[]>("/api/me/links");

  return data;
}

export async function getMe(): Promise<UserInfo> {
  const { data } = await api.get<UserInfo>("/api/me");
  return data;
}

export async function updateProfile(input: {
  username?: string;
  email?: string;
  pfp?: PFP;
}): Promise<AuthResponsePayload> {
  const parsed = parseOrThrow(updateProfilePayloadSchema, input);
  const { data } = await api.patch<AuthResponsePayload>("/api/me", parsed);
  return data;
}

export async function changePassword(input: {
  currentPassword: string;
  newPassword: string;
}): Promise<void> {
  const parsed = parseOrThrow(changePasswordSchema, input);
  await api.put("/api/me/password", parsed);
}

export interface OtpSentResponse {
  message: string;
  expiresInSeconds: number;
  resendAfterSeconds: number;
}

export async function forgotPassword(email: string): Promise<OtpSentResponse> {
  const parsed = parseOrThrow(forgotPasswordSchema, { email });
  const { data } = await api.post<OtpSentResponse>(
    "/api/auth/forgot-password",
    parsed,
    { skipAuth: true },
  );
  return data;
}

export async function verifyResetOtp(input: {
  email: string;
  otp: string;
}): Promise<void> {
  const parsed = parseOrThrow(verifyResetOtpPayloadSchema, input);
  await api.post("/api/auth/verify-reset-otp", parsed, { skipAuth: true });
}

export async function resetPassword(input: {
  email: string;
  otp: string;
  newPassword: string;
}): Promise<void> {
  const parsed = parseOrThrow(resetPasswordPayloadSchema, input);
  await api.post("/api/auth/reset-password", parsed, { skipAuth: true });
}

export async function requestAccountDeleteOtp(): Promise<OtpSentResponse> {
  const { data } = await api.post<OtpSentResponse>("/api/me/delete-otp");
  return data;
}

export async function deleteAccount(otp: string): Promise<void> {
  const parsed = parseOrThrow(deleteAccountSchema, { otp });
  await api.delete("/api/me", { data: parsed });
}

export async function deleteMyLink(shortCode: string): Promise<void> {
  const parsedCode = parseOrThrow(shortCodeSchema, shortCode);
  await api.delete(`/api/me/links/${encodeURIComponent(parsedCode)}`);
}

export interface LogFileResponse {
  name: string;
  exists: boolean;
  size: number;
  lastModified: string | null;
  lines: string[];
}

export async function getAdminLogs(limit = 1000): Promise<LogFileResponse[]> {
  const parsedLimit = parseOrThrow(logLimitSchema, limit);
  const { data } = await api.get<LogFileResponse[]>("/api/admin/logs", {
    params: { limit: parsedLimit },
  });
  return data;
}

export async function getAdminLogRaw(fileName: string): Promise<string> {
  const parsedName = parseOrThrow(logFileNameSchema, fileName);
  const { data } = await api.get<string>(
    `/api/admin/logs/${encodeURIComponent(parsedName)}`,
    {
      responseType: "text",
      transformResponse: [(value) => value],
    },
  );
  return data;
}
