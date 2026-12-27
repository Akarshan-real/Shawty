package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.enums.EmailReason;
import io.github.akarshanreal.shawty.enums.OtpPurpose;
import io.github.akarshanreal.shawty.exceptions.InvalidRequestException;
import io.github.akarshanreal.shawty.exceptions.RateLimitExceededException;
import io.github.akarshanreal.shawty.exceptions.ServiceUnavailableException;
import io.github.akarshanreal.shawty.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> valueOps;
    @Mock
    private WorkerEmailService workerEmailService;

    private OtpService otpService;
    private User user;

    @BeforeEach
    void setUp() {
        lenient().when(redis.opsForValue()).thenReturn(valueOps);
        otpService = new OtpService(redis, workerEmailService);
        user = User.builder().id(42L).username("zoro").email("zoro@example.com").build();
    }

    @Test
    void requestOtpStoresSha256HashAndSendsEmail() {
        when(workerEmailService.isConfigured()).thenReturn(true);
        when(redis.getExpire("otp:cooldown:password_reset:42", TimeUnit.SECONDS)).thenReturn(-2L);
        when(workerEmailService.sendOtp(eq("zoro@example.com"), eq("zoro"),
                eq(EmailReason.PASSWORD_RESET_OTP), anyString(), eq(10)))
                .thenReturn(true);

        otpService.requestOtp(user, OtpPurpose.PASSWORD_RESET);

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(workerEmailService).sendOtp(eq("zoro@example.com"), eq("zoro"),
                eq(EmailReason.PASSWORD_RESET_OTP), otpCaptor.capture(), eq(10));

        String rawOtp = otpCaptor.getValue();
        assertTrue(rawOtp.matches("\\d{6}"));

        verify(valueOps).set("otp:password_reset:42", OtpService.sha256Hex(rawOtp), OtpService.OTP_TTL);
        verify(valueOps).set("otp:cooldown:password_reset:42", "1", OtpService.RESEND_COOLDOWN);
    }

    @Test
    void requestOtpRejectsDuringCooldownAndFailsClosedWhenUnavailable() {
        when(workerEmailService.isConfigured()).thenReturn(false);
        assertThrows(ServiceUnavailableException.class,
                () -> otpService.requestOtp(user, OtpPurpose.ACCOUNT_DELETE));

        when(workerEmailService.isConfigured()).thenReturn(true);
        when(redis.getExpire("otp:cooldown:account_delete:42", TimeUnit.SECONDS)).thenReturn(45L);
        RateLimitExceededException cooldown = assertThrows(RateLimitExceededException.class,
                () -> otpService.requestOtp(user, OtpPurpose.ACCOUNT_DELETE));
        assertEquals(45L, cooldown.getRetryAfterSeconds());

        when(redis.getExpire("otp:cooldown:account_delete:42", TimeUnit.SECONDS))
                .thenThrow(new RedisConnectionFailureException("down"));
        assertThrows(ServiceUnavailableException.class,
                () -> otpService.requestOtp(user, OtpPurpose.ACCOUNT_DELETE));
    }

    @Test
    void verifyAndConsumeChecksHashAndInvalidatesAfterMaxAttempts() {
        when(valueOps.get("otp:account_delete:42")).thenReturn(OtpService.sha256Hex("654321"));

        when(valueOps.increment("otp:attempts:account_delete:42")).thenReturn(1L);
        assertThrows(InvalidRequestException.class,
                () -> otpService.verifyAndConsume(user, OtpPurpose.ACCOUNT_DELETE, "000000"));

        when(valueOps.increment("otp:attempts:account_delete:42")).thenReturn((long) OtpService.MAX_ATTEMPTS);
        assertThrows(InvalidRequestException.class,
                () -> otpService.verifyAndConsume(user, OtpPurpose.ACCOUNT_DELETE, "000000"));

        otpService.verifyAndConsume(user, OtpPurpose.ACCOUNT_DELETE, "654321");
        verify(workerEmailService, org.mockito.Mockito.never())
                .sendOtp(anyString(), anyString(), org.mockito.ArgumentMatchers.any(), anyString(), anyInt());
    }
}
