package io.github.akarshanreal.shawty.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.worker")
public record WorkerProperties(
        String url,
        String secret,
        String publicBaseUrl
) {

    public WorkerProperties {
        if (url == null) {
            url = "";
        }
        if (secret == null) {
            secret = "";
        }
        if (publicBaseUrl == null || publicBaseUrl.isBlank()) {
            publicBaseUrl = "https://api-shawty.leshgo.win";
        }
    }

    public boolean isConfigured() {
        return !url.isBlank() && !secret.isBlank();
    }
}
