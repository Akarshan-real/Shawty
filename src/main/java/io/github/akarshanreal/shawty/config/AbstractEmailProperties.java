package io.github.akarshanreal.shawty.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for Abstract Email Intelligence (Email Reputation API v1).
 */
@ConfigurationProperties(prefix = "app.abstract-email")
public record AbstractEmailProperties(
        String apiKey,
        String baseUrl
) {

    public static final String DEFAULT_BASE_URL = "https://emailreputation.abstractapi.com/v1/";

    public AbstractEmailProperties {
        if (apiKey == null) {
            apiKey = "";
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = DEFAULT_BASE_URL;
        }
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }
}
