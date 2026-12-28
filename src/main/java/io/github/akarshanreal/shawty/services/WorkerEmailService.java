package io.github.akarshanreal.shawty.services;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.akarshanreal.shawty.config.WorkerProperties;
import io.github.akarshanreal.shawty.enums.EmailReason;
import io.github.akarshanreal.shawty.models.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Non-blocking HTTP client for the Cloudflare Hono email worker.
 * No-ops gracefully when WORKER_URL / WORKER_API_SECRET are not configured.
 */
@Slf4j
@Service
@EnableConfigurationProperties(WorkerProperties.class)
public class WorkerEmailService {

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final WorkerProperties properties;
    private final ObjectMapper objectMapper;
    private final boolean prod;

    @Autowired
    public WorkerEmailService(WorkerProperties properties,
                              ObjectMapper objectMapper,
                              @Value("${app.prod:false}") boolean prod) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.prod = prod;
    }

    public WorkerEmailService(WorkerProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, false);
    }

    public record ExpiringLinkPayload(
            String shortCode,
            String shortUrl,
            String longUrl,
            Instant expiresAt
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record WorkerEnqueueRequest(
            String email,
            String username,
            EmailReason reason,
            List<ExpiringLinkPayload> links,
            String otp,
            Integer expiresInMinutes
    ) {
    }

    public boolean isConfigured() {
        return properties.isConfigured(prod);
    }

    public String publicBaseUrl() {
        String base = properties.resolvedPublicBaseUrl(prod);
        return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    @Async
    public void sendWelcomeEmail(User user) {
        if (user == null || user.getEmail() == null) {
            return;
        }
        sendSync(user.getEmail(), user.getUsername(), EmailReason.WELCOME, null);
    }

    public boolean sendSync(String email,
                            String username,
                            EmailReason reason,
                            List<ExpiringLinkPayload> links) {
        return sendSync(email, username, reason, links, null, null);
    }

    public boolean sendOtp(String email,
                           String username,
                           EmailReason reason,
                           String otp,
                           int expiresInMinutes) {
        return sendSync(email, username, reason, null, otp, expiresInMinutes);
    }

    private boolean sendSync(String email,
                             String username,
                             EmailReason reason,
                             List<ExpiringLinkPayload> links,
                             String otp,
                             Integer expiresInMinutes) {
        if (!isConfigured()) {
            log.debug("event=worker_email_skipped reason={} cause=not_configured", reason);
            return false;
        }

        String baseUrl = properties.resolvedUrl(prod);
        String endpoint = (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl) + "/enqueue";

        try {
            String json = objectMapper.writeValueAsString(
                    new WorkerEnqueueRequest(email, username, reason, links, otp, expiresInMinutes));
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + properties.secret())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("event=worker_email_sent reason={} status={}", reason, response.statusCode());
                return true;
            }
            log.warn("event=worker_email_failed reason={} status={}", reason, response.statusCode());
            return false;
        } catch (Exception e) {
            log.warn("event=worker_email_failed reason={} error={}", reason, e.getClass().getSimpleName());
            return false;
        }
    }
}
