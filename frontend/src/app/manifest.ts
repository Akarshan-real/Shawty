import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "Shawty — URL Shortener",
    short_name: "Shawty",
    description:
      "Fast, SSRF-safe URL shortener with 4-character Base62 links and self-healing expiry.",
    start_url: "/",
    display: "standalone",
    background_color: "#030303",
    theme_color: "#030303",
    icons: [
      {
        src: "/icons/favicon.jfif",
        sizes: "any",
        type: "image/jpeg",
      },
    ],
  };
}
