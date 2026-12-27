package io.github.akarshanreal.shawty.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Redis cache for links in both directions:
 * long URL -> link snapshot and short code -> link snapshot.
 * All Redis failures are swallowed so the app falls back to PostgreSQL.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LinkCacheService {

    public static final Duration CACHE_TTL = Duration.ofHours(1);
    public static final Duration NEAR_EXPIRY_THRESHOLD = Duration.ofMinutes(5);

    private static final Duration HIT_COUNTER_TTL = Duration.ofHours(24);
    private static final Duration REFRESH_LOCK_TTL = Duration.ofMinutes(2);
    private static final long FAILURE_LOG_INTERVAL_MS = 60_000L;

    private static final String LONG_KEY_PREFIX = "link:long:";
    private static final String CODE_KEY_PREFIX = "link:code:";
    private static final String HITS_KEY_PREFIX = "link:hits:";
    private static final String REFRESH_LOCK_PREFIX = "lock:refresh:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Long> lastFailureWarnAt = new ConcurrentHashMap<>();

    public record CacheHit(CachedLink link, Duration ttl) {
    }

    public Optional<CacheHit> getByLongUrl(String longUrl) {
        return readCacheEntry(longKey(longUrl));
    }

    public Optional<CacheHit> getByShortCode(String shortCode) {
        return readCacheEntry(codeKey(shortCode));
    }

    public void cache(CachedLink link) {
        try {
            Instant now = Instant.now();
            if (link.isExpired(now)) {
                return;
            }

            Duration ttl = cacheTtl(link.expiresAt(), now);
            if (ttl.isZero() || ttl.isNegative()) {
                return;
            }

            String json = objectMapper.writeValueAsString(link);
            redis.opsForValue().set(longKey(link.longUrl()), json, ttl);
            redis.opsForValue().set(codeKey(link.shortCode()), json, ttl);
        } catch (Exception e) {
            logFailure("cache_write", link.shortCode(), e);
        }
    }

    public void evict(CachedLink link) {
        evict(link.longUrl(), link.shortCode());
    }

    public void evict(String longUrl, String shortCode) {
        try {
            redis.delete(longKey(longUrl));
            redis.delete(codeKey(shortCode));
        } catch (Exception e) {
            logFailure("cache_evict", shortCode, e);
        }
    }

    public void evictOnDelete(String longUrl, String shortCode) {
        try {
            redis.delete(longKey(longUrl));
            redis.delete(codeKey(shortCode));
            redis.delete(hitsKey(shortCode));
            redis.delete(lockKey(shortCode));
        } catch (Exception e) {
            logFailure("cache_evict", shortCode, e);
        }
    }

    public long incrementHits(String shortCode) {
        try {
            String key = hitsKey(shortCode);
            Long hits = redis.opsForValue().increment(key);
            if (hits != null && hits == 1L) {
                redis.expire(key, HIT_COUNTER_TTL);
            }
            return hits == null ? 0L : hits;
        } catch (Exception e) {
            logFailure("hits_increment", shortCode, e);
            return 0L;
        }
    }

    public long getHits(String shortCode) {
        try {
            String value = redis.opsForValue().get(hitsKey(shortCode));
            return value == null ? 0L : Long.parseLong(value);
        } catch (Exception e) {
            logFailure("hits_read", shortCode, e);
            return 0L;
        }
    }

    public boolean tryAcquireRefreshLock(String shortCode) {
        try {
            return Boolean.TRUE.equals(
                    redis.opsForValue().setIfAbsent(lockKey(shortCode), "1", REFRESH_LOCK_TTL));
        } catch (Exception e) {
            logFailure("refresh_lock_acquire", shortCode, e);
            return false;
        }
    }

    public void releaseRefreshLock(String shortCode) {
        try {
            redis.delete(lockKey(shortCode));
        } catch (Exception e) {
            logFailure("refresh_lock_release", shortCode, e);
        }
    }

    private Optional<CacheHit> readCacheEntry(String key) {
        try {
            String json = redis.opsForValue().get(key);
            if (json == null) {
                return Optional.empty();
            }

            CachedLink link = objectMapper.readValue(json, CachedLink.class);
            Long ttlSeconds = redis.getExpire(key, TimeUnit.SECONDS);
            Duration ttl = ttlSeconds == null || ttlSeconds < 0
                    ? Duration.ZERO
                    : Duration.ofSeconds(ttlSeconds);

            return Optional.of(new CacheHit(link, ttl));
        } catch (Exception e) {
            logFailure("cache_read", key, e);
            return Optional.empty();
        }
    }

    /**
     * Redis failures fall back to PostgreSQL. During an outage every operation would
     * fail, so one warning per operation type per minute is emitted and the rest is
     * kept at DEBUG to protect the small rotating log budget.
     */
    private void logFailure(String operation, String target, Exception e) {
        long now = System.currentTimeMillis();
        AtomicBoolean shouldWarn = new AtomicBoolean(false);
        lastFailureWarnAt.compute(operation, (key, previous) -> {
            if (previous == null || now - previous >= FAILURE_LOG_INTERVAL_MS) {
                shouldWarn.set(true);
                return now;
            }
            return previous;
        });

        String error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        if (shouldWarn.get()) {
            log.warn("event=redis_fallback op={} target={} error={}", operation, target, error);
        } else {
            log.debug("event=redis_fallback_suppressed op={} target={} error={}", operation, target, error);
        }
    }

    private Duration cacheTtl(Instant expiresAt, Instant now) {
        if (expiresAt == null) {
            return CACHE_TTL;
        }
        Duration remaining = Duration.between(now, expiresAt);
        return remaining.compareTo(CACHE_TTL) < 0 ? remaining : CACHE_TTL;
    }

    private String longKey(String longUrl) {
        return LONG_KEY_PREFIX + sha256(longUrl);
    }

    private String codeKey(String shortCode) {
        return CODE_KEY_PREFIX + shortCode;
    }

    private String hitsKey(String shortCode) {
        return HITS_KEY_PREFIX + shortCode;
    }

    private String lockKey(String shortCode) {
        return REFRESH_LOCK_PREFIX + shortCode;
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available.", e);
        }
    }
}
