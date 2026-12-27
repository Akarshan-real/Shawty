"use client";

import axios, {
  AxiosError,
  type AxiosInstance,
  type InternalAxiosRequestConfig,
} from "axios";
import { useAuthStore, type AuthResponsePayload } from "@/hooks/useZustand";

const API_BASE_URL = (process.env.NEXT_PUBLIC_API_BASE_URL ?? "").replace(/\/$/, "");

export interface ApiErrorBody {
  timestamp?: string;
  status: number;
  error: string;
  message: string;
}

export class ApiRequestError extends Error {
  status: number;
  error: string;
  retryAfterSeconds?: number;

  constructor(body: ApiErrorBody, retryAfterHeader?: string | null) {
    super(body.message || body.error || `Request failed (${body.status})`);
    this.name = "ApiRequestError";
    this.status = body.status;
    this.error = body.error;
    if (retryAfterHeader) {
      const parsed = Number.parseInt(retryAfterHeader, 10);
      if (Number.isFinite(parsed) && parsed > 0) {
        this.retryAfterSeconds = parsed;
      }
    }
  }
}

declare module "axios" {
  export interface AxiosRequestConfig {
    skipAuth?: boolean;
    _retry?: boolean;
  }
}

export const api: AxiosInstance = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

let refreshPromise: Promise<string | null> | null = null;

async function refreshAccessToken(): Promise<string | null> {
  if (refreshPromise) {
    return refreshPromise;
  }

  refreshPromise = (async () => {
    const { refreshToken, setAuth, clearAuth } = useAuthStore.getState();
    if (!refreshToken) {
      clearAuth();
      return null;
    }

    try {
      // Bare axios call avoids interceptor recursion and omits any expired Authorization header.
      const { data } = await axios.post<AuthResponsePayload>(
        `${API_BASE_URL}/api/auth/refresh`,
        { refreshToken },
        { headers: { "Content-Type": "application/json" } },
      );
      setAuth(data);
      return data.accessToken;
    } catch {
      clearAuth();
      return null;
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

api.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  if (!config.skipAuth) {
    const token = useAuthStore.getState().accessToken;
    if (token) {
      config.headers.set("Authorization", `Bearer ${token}`);
    }
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<Partial<ApiErrorBody>>) => {
    const originalRequest = error.config;
    const status = error.response?.status;

    if (
      status === 401 &&
      originalRequest &&
      !originalRequest.skipAuth &&
      !originalRequest._retry
    ) {
      originalRequest._retry = true;
      const newAccessToken = await refreshAccessToken();
      if (newAccessToken) {
        originalRequest.headers.set("Authorization", `Bearer ${newAccessToken}`);
        return api(originalRequest);
      }
    }

    if (error.response) {
      const data = error.response.data;
      const retryAfter = error.response.headers?.["retry-after"];
      const body: ApiErrorBody = {
        timestamp: data?.timestamp,
        status: data?.status ?? error.response.status,
        error: data?.error ?? error.response.statusText ?? "Error",
        message: data?.message ?? `Request failed (${error.response.status})`,
      };
      return Promise.reject(
        new ApiRequestError(body, typeof retryAfter === "string" ? retryAfter : null),
      );
    }

    return Promise.reject(error);
  },
);

export function useAxios(): AxiosInstance {
  return api;
}
