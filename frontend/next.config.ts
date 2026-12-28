import type { NextConfig } from "next";
import { getBackendUrl, getSiteUrl, PROD } from "./src/lib/env";

const backendUrl = getBackendUrl();
const siteUrl = getSiteUrl();

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,
  reactCompiler: true,
  env: {
    NEXT_PUBLIC_PROD: String(PROD),
    NEXT_PUBLIC_SITE_URL: siteUrl,
  },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${backendUrl}/api/:path*`,
      },
      {
        source: "/:shortCode([0-9A-Za-z]{4})",
        destination: `${backendUrl}/:shortCode`,
      },
    ];
  },
};

export default nextConfig;
