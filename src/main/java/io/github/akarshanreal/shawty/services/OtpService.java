package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.enums.OtpPurpose;
import io.github.akarshanreal.shawty.exceptions.InvalidRequestException;
import io.github.akarshanreal.shawty.exceptions.RateLimitExceededException;
import io.github.akarshanreal.shawty.exceptions.ServiceUnavailableException;
import io.github.akarshanreal.shawty.models.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Generates, stores (SHA-256 hashed in Redis), emails, and verifies 6-digit OTPs.
 * Unlike caching/rate-limiting, OTP operations fail closed (503) if Redis or the worker is down.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OtpService {

    public static final Duration OTP_TTL = Duration.ofMinutes(10);
    public static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    public static final int MAX_ATTEMPTS = 5;

    private final StringRedisTemplate redis;
    private final WorkerEmailService workerEmailService;
    private final SecureRandom secureRandom = new SecureRandom();

    public void requestOtp(User user, OtpPurpose purpose) {
        if (!workerEmailService.isConfigured()) {
            throw new ServiceUnavailableException("Email verification service is not configured.");
        }

        String codeKey = codeKey(purpose, user.getId());
        String cooldownKey = cooldownKey(purpose, user.getId());
        String attemptsKey = attemptsKey(purpose, user.getId());

        Long cooldownSeconds;
        try {
            cooldownSeconds = redis.getExpire(cooldownKey, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("event=otp_redis_unavailable op=cooldown_check purpose={} error={}",
                    purpose, e.getClass().getSimpleName());
            throw new ServiceUnavailableException("Verification service is temporarily unavailable.");
        }

        if (cooldownSeconds != null && cooldownSeconds > 0) {
            long resetEpoch = Instant.now().getEpochSecond() + cooldownSeconds;
            throw new RateLimitExceededException(
                    "Please wait " + cooldownSeconds + " seconds before requesting a new code.",
                    1L, 0L, resetEpoch, cooldownSeconds);
        }

        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        String otpHash = sha256Hex(otp);

        try {
            redis.opsForValue().set(codeKey, otpHash, OTP_TTL);
            redis.opsForValue().set(attemptsKey, "0", OTP_TTL);
            redis.opsForValue().set(cooldownKey, "1", RESEND_COOLDOWN);
        } catch (Exception e) {
            log.warn("event=otp_redis_unavailable op=store purpose={} error={}",
                    purpose, e.getClass().getSimpleName());
            throw new ServiceUnavailableException("Verification service is temporarily unavailable.");
        }

        boolean sent = workerEmailService.sendOtp(
                user.getEmail(),
                user.getUsername(),
                purpose.getEmailReason(),
                otp,
                (int) OTP_TTL.toMinutes());

        if (!sent) {
            deleteQuietly(codeKey, attemptsKey, cooldownKey);
            throw new ServiceUnavailableException("Could not send verification email. Please try again.");
        }

        log.info("event=otp_sent purpose={} userId={}", purpose.getKeySegment(), user.getId());
    }

    public void verify(User user, OtpPurpose purpose, String rawOtp) {
        verifyInternal(user, purpose, rawOtp, false);
    }

    public void verifyAndConsume(User user, OtpPurpose purpose, String rawOtp) {
        verifyInternal(user, purpose, rawOtp, true);
    }

    private void verifyInternal(User user, OtpPurpose purpose, String rawOtp, boolean consume) {
        String codeKey = codeKey(purpose, user.getId());
        String attemptsKey = attemptsKey(purpose, user.getId());
        String cooldownKey = cooldownKey(purpose, user.getId());

        String expectedHash;
        try {
            expectedHash = redis.opsForValue().get(codeKey);
        } catch (Exception e) {
            log.warn("event=otp_redis_unavailable op=read purpose={} error={}",
                    purpose, e.getClass().getSimpleName());
            throw new ServiceUnavailableException("Verification service is temporarily unavailable.");
        }

        if (expectedHash == null || rawOtp == null || rawOtp.isBlank()) {
            throw new InvalidRequestException("Invalid or expired verification code.");
        }

        String candidateHash = sha256Hex(rawOtp.trim());
        boolean matches = MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                candidateHash.getBytes(StandardCharsets.UTF_8));

        if (!matches) {
            long attempts = 1L;
            try {
                Long incremented = redis.opsForValue().increment(attemptsKey);
                if (incremented != null) {
                    attempts = incremented;
                }
                if (attempts >= MAX_ATTEMPTS) {
                    redis.delete(List.of(codeKey, attemptsKey));
                }
            } catch (Exception e) {
                log.warn("event=otp_redis_unavailable op=increment_attempts purpose={} error={}",
                        purpose, e.getClass().getSimpleName());
                throw new ServiceUnavailableException("Verification service is temporarily unavailable.");
            }

            log.warn("event=otp_verification_failed purpose={} userId={} attempts={}",
                    purpose.getKeySegment(), user.getId(), attempts);

            if (attempts >= MAX_ATTEMPTS) {
                throw new InvalidRequestException("Too many incorrect attempts. Please request a new code.");
            }
            throw new InvalidRequestException("Invalid or expired verification code.");
        }

        if (consume) {
            deleteQuietly(codeKey, attemptsKey, cooldownKey);
        }
        log.info("event=otp_verified purpose={} userId={} consumed={}", purpose.getKeySegment(), user.getId(), consume);
    }

    private void deleteQuietly(String... keys) {
        try {
            redis.delete(List.of(keys));
        } catch (Exception e) {
            log.debug("event=otp_cleanup_failed error={}", e.getClass().getSimpleName());
        }
    }

    private static String codeKey(OtpPurpose purpose, Long userId) {
        return "otp:" + purpose.getKeySegment() + ":" + userId;
    }

    private static String cooldownKey(OtpPurpose purpose, Long userId) {
        return "otp:cooldown:" + purpose.getKeySegment() + ":" + userId;
    }

    private static String attemptsKey(OtpPurpose purpose, Long userId) {
        return "otp:attempts:" + purpose.getKeySegment() + ":" + userId;
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available.", e);
        }
    }
}
