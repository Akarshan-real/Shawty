function parseBooleanEnv(value: string | undefined): boolean {
  return value?.trim().toLowerCase() === "true";
}

function normalizeHttpUrl(raw: string, preferHttps: boolean): string {
  const trimmed = raw.trim().replace(/^["']|["']$/g, "").replace(/\/$/, "");
  if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
    return trimmed;
  }
  return `${preferHttps ? "https" : "http"}://${trimmed}`;
}

export const PROD: boolean = parseBooleanEnv(
  process.env.PROD ?? process.env.NEXT_PUBLIC_PROD,
);

const DEV_BACKEND_DEFAULT = "http://localhost:8080";
const PROD_BACKEND_DEFAULT = "https://api-shawty.leshgo.win";
const DEV_SITE_DEFAULT = "http://localhost:3000";
const PROD_SITE_DEFAULT = "https://shawty.leshgo.win";

export function getBackendUrl(): string {
  const explicit = process.env.BACKEND_URL?.trim();
  if (explicit) {
    return normalizeHttpUrl(explicit, true);
  }
  const target = PROD
    ? process.env.PROD_BACKEND_URL || PROD_BACKEND_DEFAULT
    : process.env.DEV_BACKEND_URL || DEV_BACKEND_DEFAULT;
  return normalizeHttpUrl(target, PROD);
}

export function getSiteUrl(): string {
  const explicit = process.env.NEXT_PUBLIC_SITE_URL?.trim();
  if (explicit) {
    return normalizeHttpUrl(explicit, PROD);
  }
  const target = PROD
    ? process.env.NEXT_PUBLIC_PROD_SITE_URL || PROD_SITE_DEFAULT
    : process.env.NEXT_PUBLIC_DEV_SITE_URL || DEV_SITE_DEFAULT;
  return normalizeHttpUrl(target, PROD);
}

export const API_BASE_URL: string = (
  process.env.NEXT_PUBLIC_API_BASE_URL?.trim() ||
  (PROD
    ? process.env.NEXT_PUBLIC_PROD_API_BASE_URL?.trim() || ""
    : process.env.NEXT_PUBLIC_DEV_API_BASE_URL?.trim() || "")
).replace(/\/$/, "");
