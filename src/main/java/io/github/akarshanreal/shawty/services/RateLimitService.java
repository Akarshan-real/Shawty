package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.config.RateLimitProperties;
import io.github.akarshanreal.shawty.exceptions.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Redis-backed fixed-window rate limiter using an atomic Lua script.
 * Fails open when Redis is unreachable so core traffic degrades gracefully.
 */
@Slf4j
@Service
public class RateLimitService {

    public static final String HEADER_LIMIT = "X-RateLimit-Limit";
    public static final String HEADER_REMAINING = "X-RateLimit-Remaining";
    public static final String HEADER_RESET = "X-RateLimit-Reset";
    public static final String HEADER_RETRY_AFTER = "Retry-After";

    private static final String KEY_PREFIX = "rl:";
    private static final long FAILURE_LOG_INTERVAL_MS = 60_000L;

    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> FIXED_WINDOW_SCRIPT = buildScript();

    private final StringRedisTemplate redis;
    private final RateLimitProperties properties;
    private final ConcurrentHashMap<String, Long> lastFailureWarnAt = new ConcurrentHashMap<>();

    public RateLimitService(StringRedisTemplate redis, RateLimitProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public record RateLimitResult(
            boolean enforced,
            boolean allowed,
            long limit,
            long remaining,
            long resetEpochSeconds,
            long retryAfterSeconds
    ) {
        static RateLimitResult failOpen() {
            return new RateLimitResult(false, true, 0L, 0L, 0L, 0L);
        }
    }

    public void enforce(String policyName,
                        String scope,
                        String subject,
                        RateLimitProperties.Policy policy,
                        HttpServletResponse response) {
        if (!properties.isEnabled() || subject == null || subject.isBlank()) {
            return;
        }

        RateLimitResult result = consume(policyName, policy, subject);
        if (!result.enforced()) {
            return;
        }

        applyHeadersIfStricter(response, result);

        if (!result.allowed()) {
            log.warn("event=rate_limit_exceeded policy={} scope={} limit={} retryAfterSec={}",
                    policyName, scope, result.limit(), result.retryAfterSeconds());
            throw new RateLimitExceededException(
                    result.limit(),
                    result.remaining(),
                    result.resetEpochSeconds(),
                    result.retryAfterSeconds());
        }
    }

    public void checkLoginAccount(String usernameOrEmail, HttpServletResponse response) {
        if (!properties.isEnabled() || usernameOrEmail == null || usernameOrEmail.isBlank()) {
            return;
        }
        String normalizedAccount = usernameOrEmail.trim().toLowerCase(Locale.ROOT);
        enforce("login_account", "account", normalizedAccount, properties.policies().login(), response);
    }

    public String resolveClientIp(HttpServletRequest request) {
        String headerName = properties.clientIpHeader() == null ? "" : properties.clientIpHeader().trim();
        if (!headerName.isEmpty()) {
            String headerValue = request.getHeader(headerName);
            String candidate = extractFirstIp(headerValue);
            if (candidate != null) {
                return candidate;
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr == null || remoteAddr.isBlank() ? "unknown" : remoteAddr.trim();
    }

    private String extractFirstIp(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return null;
        }
        int commaIndex = headerValue.indexOf(',');
        String first = (commaIndex >= 0 ? headerValue.substring(0, commaIndex) : headerValue).trim();
        if (first.isEmpty() || first.length() > 64) {
            return null;
        }
        return first;
    }

    @SuppressWarnings("unchecked")
    private RateLimitResult consume(String policyName, RateLimitProperties.Policy policy, String subject) {
        long limit = policy.limit();
        long windowMs = policy.window().toMillis();

        String key = KEY_PREFIX + policyName + ":" + sha256(subject);

        try {
            List<Object> raw = redis.execute(
                    FIXED_WINDOW_SCRIPT,
                    List.of(key),
                    String.valueOf(windowMs));

            if (raw == null || raw.size() < 2) {
                return RateLimitResult.failOpen();
            }

            long count = toLong(raw.get(0), 1L);
            long ttlMs = Math.max(1L, toLong(raw.get(1), windowMs));

            boolean allowed = count <= limit;
            long remaining = Math.max(0L, limit - count);
            long retryAfterSeconds = Math.max(1L, (ttlMs + 999L) / 1000L);
            long resetEpochSeconds = (System.currentTimeMillis() + ttlMs + 999L) / 1000L;

            return new RateLimitResult(true, allowed, limit, remaining, resetEpochSeconds, retryAfterSeconds);
        } catch (Exception e) {
            logFailure(policyName, e);
            return RateLimitResult.failOpen();
        }
    }

    private void applyHeadersIfStricter(HttpServletResponse response, RateLimitResult result) {
        String existing = response.getHeader(HEADER_REMAINING);
        if (existing != null) {
            try {
                long existingRemaining = Long.parseLong(existing);
                if (existingRemaining <= result.remaining() && result.allowed()) {
                    return;
                }
            } catch (NumberFormatException ignored) {
                // Overwrite unparseable value.
            }
        }
        response.setHeader(HEADER_LIMIT, String.valueOf(result.limit()));
        response.setHeader(HEADER_REMAINING, String.valueOf(result.remaining()));
        response.setHeader(HEADER_RESET, String.valueOf(result.resetEpochSeconds()));
    }

    private void logFailure(String policyName, Exception e) {
        long now = System.currentTimeMillis();
        AtomicBoolean shouldWarn = new AtomicBoolean(false);
        lastFailureWarnAt.compute(policyName, (key, previous) -> {
            if (previous == null || now - previous >= FAILURE_LOG_INTERVAL_MS) {
                shouldWarn.set(true);
                return now;
            }
            return previous;
        });

        String error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        if (shouldWarn.get()) {
            log.warn("event=rate_limit_redis_fallback policy={} error={}", policyName, error);
        } else {
            log.debug("event=rate_limit_redis_fallback_suppressed policy={} error={}", policyName, error);
        }
    }

    private static long toLong(Object value, long fallback) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available.", e);
        }
    }

    @SuppressWarnings("rawtypes")
    private static DefaultRedisScript<List> buildScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setScriptText("""
                local current = redis.call('INCR', KEYS[1])
                local ttl = redis.call('PTTL', KEYS[1])
                if current == 1 or ttl < 0 then
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                    ttl = tonumber(ARGV[1])
                end
                return {current, ttl}
                """);
        script.setResultType(List.class);
        return script;
    }
}
