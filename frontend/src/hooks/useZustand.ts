"use client";

import { create } from "zustand";
import { createJSONStorage, persist } from "zustand/middleware";
import type { PFP } from "@/types/Pfp";

export type UserRole = "USER" | "ADMIN";

export interface UserInfo {
  id: number;
  username: string;
  email: string;
  role: UserRole;
  pfp?: PFP;
}

export interface AuthResponsePayload {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  refreshExpiresIn: number;
  user: UserInfo;
}

interface AuthState {
  user: UserInfo | null;
  accessToken: string | null;
  refreshToken: string | null;
  accessTokenExpiresAt: number | null;
  hasHydrated: boolean;

  setAuth: (payload: AuthResponsePayload) => void;
  setTokens: (accessToken: string, refreshToken: string, expiresInSeconds?: number) => void;
  setUser: (user: UserInfo | null) => void;
  clearAuth: () => void;
  setHasHydrated: (hydrated: boolean) => void;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      user: null,
      accessToken: null,
      refreshToken: null,
      accessTokenExpiresAt: null,
      hasHydrated: false,

      setAuth: (payload) =>
        set({
          user: payload.user,
          accessToken: payload.accessToken,
          refreshToken: payload.refreshToken,
          accessTokenExpiresAt: Date.now() + payload.expiresIn * 1000,
        }),

      setTokens: (accessToken, refreshToken, expiresInSeconds) =>
        set({
          accessToken,
          refreshToken,
          accessTokenExpiresAt:
            expiresInSeconds !== undefined ? Date.now() + expiresInSeconds * 1000 : null,
        }),

      setUser: (user) => set({ user }),

      clearAuth: () =>
        set({
          user: null,
          accessToken: null,
          refreshToken: null,
          accessTokenExpiresAt: null,
        }),

      setHasHydrated: (hasHydrated) => set({ hasHydrated }),
    }),
    {
      name: "shawty-auth",
      storage: createJSONStorage(() => localStorage),
      partialize: (state) => ({
        user: state.user,
        accessToken: state.accessToken,
        refreshToken: state.refreshToken,
        accessTokenExpiresAt: state.accessTokenExpiresAt,
      }),
      onRehydrateStorage: () => (state) => {
        state?.setHasHydrated(true);
      },
    },
  ),
);
