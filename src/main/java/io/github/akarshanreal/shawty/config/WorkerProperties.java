package io.github.akarshanreal.shawty.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "app.worker")
public record WorkerProperties(
        String url,
        String devUrl,
        String prodUrl,
        String secret,
        String publicBaseUrl,
        String devPublicBaseUrl,
        String prodPublicBaseUrl
) {

    public WorkerProperties(String url, String secret, String publicBaseUrl) {
        this(
                url,
                "",
                "https://worker-shawty.leshgo.win",
                secret,
                publicBaseUrl,
                "http://localhost:8080",
                "https://api-shawty.leshgo.win"
        );
    }

    @ConstructorBinding
    public WorkerProperties {
        if (url == null) {
            url = "";
        }
        if (devUrl == null) {
            devUrl = "";
        }
        if (prodUrl == null) {
            prodUrl = "";
        }
        if (secret == null) {
            secret = "";
        }
        if (publicBaseUrl == null) {
            publicBaseUrl = "";
        }
        if (devPublicBaseUrl == null || devPublicBaseUrl.isBlank()) {
            devPublicBaseUrl = "http://localhost:8080";
        }
        if (prodPublicBaseUrl == null || prodPublicBaseUrl.isBlank()) {
            prodPublicBaseUrl = "https://api-shawty.leshgo.win";
        }
    }

    public String resolvedUrl(boolean prod) {
        String raw = !url.isBlank() ? url : (prod ? prodUrl : devUrl);
        return normalizeUrl(raw, prod);
    }

    public String resolvedPublicBaseUrl(boolean prod) {
        String raw = !publicBaseUrl.isBlank() ? publicBaseUrl : (prod ? prodPublicBaseUrl : devPublicBaseUrl);
        return normalizeUrl(raw, prod);
    }

    private static String normalizeUrl(String raw, boolean prod) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim().replaceAll("^[\"']+|[\"']+$", "").trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        boolean isLocal = trimmed.startsWith("localhost") || trimmed.startsWith("127.0.0.1");
        return (prod && !isLocal ? "https://" : "http://") + trimmed;
    }

    public boolean isConfigured(boolean prod) {
        return !resolvedUrl(prod).isBlank() && !secret.isBlank();
    }

    public boolean isConfigured() {
        return isConfigured(false);
    }
}
