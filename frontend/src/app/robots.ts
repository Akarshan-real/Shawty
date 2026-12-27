import type { MetadataRoute } from "next";

export default function robots(): MetadataRoute.Robots {
  return {
    rules: [
      {
        userAgent: "*",
        allow: ["/", "/login", "/signup", "/terms", "/privacy"],
        disallow: ["/api/", "/profile/", "/admin/", "/change-password"],
      },
    ],
    sitemap: "https://shawty.leshgo.win/sitemap.xml",
    host: "https://shawty.leshgo.win",
  };
}
