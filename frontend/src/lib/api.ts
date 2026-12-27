"use client";

import { api, ApiRequestError, type ApiErrorBody } from "@/hooks/useAxios";
import { useAuthStore, type AuthResponsePayload, type UserInfo } from "@/hooks/useZustand";
import type { PFP } from "@/types/Pfp";

export { ApiRequestError, type ApiErrorBody };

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
  const { data } = await api.post<AuthResponsePayload>("/api/users/register", input, {
    skipAuth: true,
  });
  return data;
}

export async function loginUser(input: {
  usernameOrEmail: string;
  password: string;
}): Promise<AuthResponsePayload> {
  const { data } = await api.post<AuthResponsePayload>("/api/users/login", input, {
    skipAuth: true,
  });

  return data;
}

export async function shortenLink(longUrl: string): Promise<LinkResponse> {
  const isAuthenticated = Boolean(useAuthStore.getState().accessToken);
  const path = isAuthenticated ? "/api/me/links" : "/api/links";

  const { data } = await api.post<LinkResponse>(
    path,
    { longUrl },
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
  const { data } = await api.patch<AuthResponsePayload>("/api/me", input);
  return data;
}

export async function changePassword(input: {
  currentPassword: string;
  newPassword: string;
}): Promise<void> {
  await api.put("/api/me/password", input);
}

export interface OtpSentResponse {
  message: string;
  expiresInSeconds: number;
  resendAfterSeconds: number;
}

export async function forgotPassword(email: string): Promise<OtpSentResponse> {
  const { data } = await api.post<OtpSentResponse>(
    "/api/auth/forgot-password",
    { email },
    { skipAuth: true },
  );
  return data;
}

export async function resetPassword(input: {
  email: string;
  otp: string;
  newPassword: string;
}): Promise<void> {
  await api.post("/api/auth/reset-password", input, { skipAuth: true });
}

export async function requestAccountDeleteOtp(): Promise<OtpSentResponse> {
  const { data } = await api.post<OtpSentResponse>("/api/me/delete-otp");
  return data;
}

export async function deleteAccount(otp: string): Promise<void> {
  await api.delete("/api/me", { data: { otp } });
}

export async function deleteMyLink(shortCode: string): Promise<void> {
  await api.delete(`/api/me/links/${encodeURIComponent(shortCode)}`);
}

export interface LogFileResponse {
  name: string;
  exists: boolean;
  size: number;
  lastModified: string | null;
  lines: string[];
}

export async function getAdminLogs(limit = 1000): Promise<LogFileResponse[]> {
  const { data } = await api.get<LogFileResponse[]>("/api/admin/logs", {
    params: { limit },
  });
  return data;
}

export async function getAdminLogRaw(fileName: string): Promise<string> {
  const { data } = await api.get<string>(
    `/api/admin/logs/${encodeURIComponent(fileName)}`,
    {
      responseType: "text",
      transformResponse: [(value) => value],
    },
  );
  return data;
}
