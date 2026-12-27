package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.config.RateLimitProperties;
import io.github.akarshanreal.shawty.exceptions.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock
    private StringRedisTemplate redis;

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        RateLimitProperties props = new RateLimitProperties(
                true,
                "X-Forwarded-For",
                new RateLimitProperties.Policies(
                        new RateLimitProperties.Policy(2, Duration.ofMinutes(1)),
                        null, null, null,
                        new RateLimitProperties.Policy(2, Duration.ofMinutes(15)),
                        null, null, null, null));
        rateLimitService = new RateLimitService(redis, props);
    }

    @Test
    void enforcesLimitAndSetsHeaders() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(redis.execute(any(), anyList(), any())).thenReturn(List.of(1L, 60_000L));

        rateLimitService.enforce("guest_shorten", "ip", "198.51.100.1",
                new RateLimitProperties.Policy(2, Duration.ofMinutes(1)), response);

        assertEquals("2", response.getHeader(RateLimitService.HEADER_LIMIT));
        assertEquals("1", response.getHeader(RateLimitService.HEADER_REMAINING));

        when(redis.execute(any(), anyList(), any())).thenReturn(List.of(3L, 45_000L));
        RateLimitExceededException ex = assertThrows(RateLimitExceededException.class,
                () -> rateLimitService.enforce("guest_shorten", "ip", "198.51.100.1",
                        new RateLimitProperties.Policy(2, Duration.ofMinutes(1)), response));
        assertEquals(45L, ex.getRetryAfterSeconds());
        assertEquals(0L, ex.getRemaining());
    }

    @Test
    void failsOpenWhenRedisIsUnavailable() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(redis.execute(any(), anyList(), any()))
                .thenThrow(new RedisConnectionFailureException("Redis down"));

        assertDoesNotThrow(() -> rateLimitService.enforce("guest_shorten", "ip", "198.51.100.2",
                new RateLimitProperties.Policy(2, Duration.ofMinutes(1)), response));
    }

    @Test
    void resolvesFirstIpFromConfiguredHeaderWithRemoteAddrFallback() {
        MockHttpServletRequest withHeader = new MockHttpServletRequest();
        withHeader.addHeader("X-Forwarded-For", "203.0.113.10, 10.0.0.1");
        withHeader.setRemoteAddr("127.0.0.1");
        assertEquals("203.0.113.10", rateLimitService.resolveClientIp(withHeader));

        MockHttpServletRequest withoutHeader = new MockHttpServletRequest();
        withoutHeader.setRemoteAddr("198.51.100.99");
        assertEquals("198.51.100.99", rateLimitService.resolveClientIp(withoutHeader));
    }
}
