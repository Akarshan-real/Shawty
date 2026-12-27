import type { NextConfig } from "next";

const rawBackendUrl = (process.env.BACKEND_URL ?? "http://localhost:8080").trim().replace(/\/$/, "");
const backendUrl =
  rawBackendUrl.startsWith("http://") || rawBackendUrl.startsWith("https://")
    ? rawBackendUrl
    : `https://${rawBackendUrl}`;

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,
  reactCompiler: true,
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
