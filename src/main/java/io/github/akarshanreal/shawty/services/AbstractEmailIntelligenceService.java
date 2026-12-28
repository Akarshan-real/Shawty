package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.config.AbstractEmailProperties;
import io.github.akarshanreal.shawty.dtos.EmailIntelligenceResult;
import io.github.akarshanreal.shawty.exceptions.InvalidRequestException;
import io.github.akarshanreal.shawty.exceptions.ServiceUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Server-only client for Abstract Email Intelligence (Email Reputation API v1).
 */
@Slf4j
@Service
@EnableConfigurationProperties(AbstractEmailProperties.class)
public class AbstractEmailIntelligenceService {

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private static final int MAX_EMAIL_LENGTH = 255;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$");

    private final AbstractEmailProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public AbstractEmailIntelligenceService(AbstractEmailProperties properties,
                                            ObjectMapper objectMapper) {
        this(
                properties,
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(CONNECT_TIMEOUT)
                        .build()
        );
    }

    AbstractEmailIntelligenceService(AbstractEmailProperties properties,
                                     ObjectMapper objectMapper,
                                     HttpClient httpClient) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    /**
     * Queries Abstract Email Reputation v1 for the supplied email address.
     */
    public EmailIntelligenceResult inspect(String rawEmail) {
        String normalizedEmail = validateAndNormalizeEmail(rawEmail);

        if (!properties.isConfigured()) {
            log.warn("event=abstract_email_skipped cause=not_configured");
            throw new ServiceUnavailableException("Email intelligence service is not configured.");
        }

        URI requestUri = UriComponentsBuilder.fromUriString(properties.baseUrl().trim())
                .queryParam("api_key", properties.apiKey().trim())
                .queryParam("email", normalizedEmail)
                .build()
                .encode()
                .toUri();

        HttpRequest request = HttpRequest.newBuilder(requestUri)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            log.warn("event=abstract_email_timeout");
            throw new ServiceUnavailableException("Email intelligence request timed out.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("event=abstract_email_interrupted");
            throw new ServiceUnavailableException("Email intelligence request was interrupted.");
        } catch (IOException e) {
            log.warn("event=abstract_email_io_error error={}", e.getClass().getSimpleName());
            throw new ServiceUnavailableException("Email intelligence service is unavailable.");
        }

        int status = response.statusCode();
        if (status == 401 || status == 403) {
            log.warn("event=abstract_email_auth_failed status={}", status);
            throw new ServiceUnavailableException("Email intelligence authentication failed.");
        }
        if (status == 429) {
            log.warn("event=abstract_email_rate_limited status=429");
            throw new ServiceUnavailableException("Email intelligence rate limit exceeded. Please try again later.");
        }
        if (status == 400 || status == 422) {
            log.warn("event=abstract_email_rejected status={}", status);
            throw new InvalidRequestException("Email address was rejected by the intelligence provider.");
        }
        if (status < 200 || status >= 300) {
            log.warn("event=abstract_email_upstream_error status={}", status);
            throw new ServiceUnavailableException("Email intelligence service is unavailable.");
        }

        return parseResponse(response.body(), normalizedEmail);
    }

    private String validateAndNormalizeEmail(String rawEmail) {
        if (rawEmail == null) {
            throw new InvalidRequestException("Email must not be blank.");
        }
        String trimmed = rawEmail.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new InvalidRequestException("Email must be a valid email address.");
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private EmailIntelligenceResult parseResponse(String body, String fallbackEmail) {
        if (body == null || body.isBlank()) {
            log.warn("event=abstract_email_empty_body");
            throw new ServiceUnavailableException("Email intelligence service returned an empty response.");
        }

        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode deliverability = root.path("email_deliverability");
            JsonNode quality = root.path("email_quality");
            JsonNode risk = root.path("email_risk");
            JsonNode sender = root.path("email_sender");
            JsonNode domain = root.path("email_domain");

            String email = textOrNull(root.get("email_address"));
            return new EmailIntelligenceResult(
                    email != null ? email : fallbackEmail,
                    textOrNull(deliverability.get("status")),
                    textOrNull(deliverability.get("status_detail")),
                    booleanOrNull(deliverability.get("is_format_valid")),
                    booleanOrNull(deliverability.get("is_smtp_valid")),
                    booleanOrNull(deliverability.get("is_mx_valid")),
                    doubleOrNull(quality.get("score")),
                    booleanOrNull(quality.get("is_disposable")),
                    booleanOrNull(quality.get("is_free_email")),
                    booleanOrNull(quality.get("is_role")),
                    booleanOrNull(quality.get("is_catchall")),
                    textOrNull(risk.get("address_risk_status")),
                    textOrNull(risk.get("domain_risk_status")),
                    textOrNull(sender.get("organization_name")),
                    textOrNull(domain.get("domain"))
            );
        } catch (Exception e) {
            log.warn("event=abstract_email_parse_failed error={}", e.getClass().getSimpleName());
            throw new ServiceUnavailableException("Email intelligence service returned an unreadable response.");
        }
    }

    private static String textOrNull(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        String value = node.asString();
        return (value == null || value.isBlank()) ? null : value;
    }

    private static Boolean booleanOrNull(JsonNode node) {
        return (node != null && node.isBoolean()) ? node.asBoolean() : null;
    }

    private static Double doubleOrNull(JsonNode node) {
        return (node != null && node.isNumber()) ? node.asDouble() : null;
    }
}
