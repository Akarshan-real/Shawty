package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.cache.CachedLink;
import io.github.akarshanreal.shawty.cache.LinkCacheService;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * Background refresh triggered when a cached link is within 5 minutes of its Redis TTL:
 * 1. verifies the target URL is still healthy (final status below 500),
 * 2. renews the DB expiry to now + 7 days only if the link is hot (> 5 cache hits)
 *    and its DB expiry is within the next 12 hours,
 * 3. re-caches the link, or marks it expired and evicts it when the target is unhealthy.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LinkRefreshService {

    public static final Duration LINK_LIFETIME = Duration.ofDays(7);
    public static final Duration RENEWAL_WINDOW = Duration.ofHours(12);
    public static final long HOT_HIT_THRESHOLD = 5L;

    private final LinkRepository linkRepository;
    private final LinkCacheService linkCacheService;
    private final UrlValidator urlValidator;

    @Async
    public void refreshAsync(CachedLink cached) {
        String shortCode = cached.shortCode();

        if (!linkCacheService.tryAcquireRefreshLock(shortCode)) {
            log.debug("event=link_refresh_skipped shortCode={} reason=lock_active", shortCode);
            return;
        }

        try {
            boolean alive = urlValidator.isAlive(cached.longUrl()).join();

            Link link = linkRepository.findByShortUrl(shortCode).orElse(null);
            if (link == null) {
                log.debug("event=link_refresh_skipped shortCode={} reason=not_found", shortCode);
                linkCacheService.evict(cached);
                return;
            }

            Instant now = Instant.now();
            if (link.getExpiresAt() != null && !link.getExpiresAt().isAfter(now)) {
                log.debug("event=link_refresh_skipped shortCode={} reason=already_expired", shortCode);
                linkCacheService.evict(cached);
                return;
            }

            if (!alive) {
                log.warn("event=link_marked_unhealthy shortCode={}", shortCode);
                link.setExpiresAt(now);
                linkRepository.save(link);
                linkCacheService.evict(cached);
                return;
            }

            long hits = linkCacheService.getHits(shortCode);
            boolean shouldRenew = hits > HOT_HIT_THRESHOLD
                    && link.getExpiresAt() != null
                    && link.getExpiresAt().isBefore(now.plus(RENEWAL_WINDOW));

            if (shouldRenew) {
                Instant previousExpiresAt = link.getExpiresAt();
                Instant newExpiresAt = now.plus(LINK_LIFETIME);
                link.setExpiresAt(newExpiresAt);
                link.setExpiryNotifiedAt(null);
                link = linkRepository.save(link);
                log.info("event=link_renewed shortCode={} hits={} previousExpiresAt={} newExpiresAt={}",
                        shortCode, hits, previousExpiresAt, newExpiresAt);
            } else {
                log.debug("event=link_refresh_healthy shortCode={} hits={} expiresAt={}",
                        shortCode, hits, link.getExpiresAt());
            }

            linkCacheService.cache(CachedLink.from(link));
        } catch (Exception e) {
            log.warn("event=link_refresh_failed shortCode={} error={}", shortCode, e.getMessage());
        } finally {
            linkCacheService.releaseRefreshLock(shortCode);
        }
    }
}
