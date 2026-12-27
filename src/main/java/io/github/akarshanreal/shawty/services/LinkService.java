package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.cache.CachedLink;
import io.github.akarshanreal.shawty.cache.LinkCacheService;
import io.github.akarshanreal.shawty.exceptions.LinkExpiredException;
import io.github.akarshanreal.shawty.exceptions.LinkNotFoundException;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class LinkService {

    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int SHORT_CODE_LENGTH = 4;
    private static final int MAX_GENERATION_ATTEMPTS = 10;

    private final LinkRepository linkRepository;
    private final LinkCacheService linkCacheService;
    private final LinkRefreshService linkRefreshService;
    private final SecureRandom secureRandom = new SecureRandom();

    public Link shortenForGuest(String longUrl) {
        return shorten(longUrl, null);
    }

    public Link shorten(String longUrl, User user) {
        Instant now = Instant.now();

        Optional<LinkCacheService.CacheHit> cached = linkCacheService.getByLongUrl(longUrl);
        if (cached.isPresent()) {
            CachedLink snapshot = cached.get().link();
            if (!snapshot.isExpired(now)) {
                if (isOwnerNearExpiry(snapshot, user, now)) {
                    Optional<Link> ownerLink = linkRepository.findByLongUrl(longUrl);
                    if (ownerLink.isPresent()) {
                        return reuseExisting(ownerLink.get(), now, "cache_owner_renew", user);
                    }
                }
                handleCacheHit(snapshot, cached.get().ttl());
                log.info("event=link_reused shortCode={} userId={} source=cache",
                        snapshot.shortCode(), snapshot.userId());
                return snapshot.toLink();
            }
            log.debug("event=cache_entry_expired shortCode={} source=long", snapshot.shortCode());
            linkCacheService.evict(snapshot);
        }

        Optional<Link> existing = linkRepository.findByLongUrl(longUrl);
        if (existing.isPresent()) {
            return reuseExisting(existing.get(), now, "db", user);
        }

        return createNewLink(longUrl, user, now);
    }

    private Link createNewLink(String longUrl, User user, Instant now) {
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            String shortCode = generateShortCode();
            if (linkRepository.existsByShortUrl(shortCode)) {
                log.debug("event=short_code_collision attempt={} source=precheck", attempt + 1);
                continue;
            }

            Link candidate = Link.builder()
                    .longUrl(longUrl)
                    .shortUrl(shortCode)
                    .user(user)
                    .expiresAt(now.plus(LinkRefreshService.LINK_LIFETIME))
                    .build();

            try {
                Link saved = linkRepository.saveAndFlush(candidate);
                linkCacheService.cache(CachedLink.from(saved));
                log.info("event=link_created shortCode={} userId={} expiresAt={}",
                        saved.getShortUrl(), user == null ? null : user.getId(), saved.getExpiresAt());
                return saved;
            } catch (DataIntegrityViolationException ex) {
                // A concurrent request may have inserted the same long URL first.
                Optional<Link> concurrent = linkRepository.findByLongUrl(longUrl);
                if (concurrent.isPresent()) {
                    return reuseExisting(concurrent.get(), Instant.now(), "db_concurrent", user);
                }
                // Otherwise the short code collided with another link; retry with a fresh code.
                log.debug("event=short_code_collision attempt={} source=save", attempt + 1);
            }
        }

        throw new IllegalStateException(
                "Could not generate a unique short URL after " + MAX_GENERATION_ATTEMPTS + " attempts.");
    }

    private Link reuseExisting(Link link, Instant now, String source, User requester) {
        boolean reactivated = false;
        boolean expired = link.getExpiresAt() != null && !link.getExpiresAt().isAfter(now);
        boolean ownerRenewing = requester != null
                && link.getUser() != null
                && link.getUser().getId().equals(requester.getId())
                && link.getExpiresAt() != null
                && link.getExpiresAt().isBefore(now.plus(LinkRefreshService.RENEWAL_WINDOW));

        if (expired || ownerRenewing) {
            // Controller re-validated the URL; expired links or owner re-submissions within 12h reset to 7 days.
            link.setExpiresAt(now.plus(LinkRefreshService.LINK_LIFETIME));
            link.setExpiryNotifiedAt(null);
            link = linkRepository.save(link);
            reactivated = true;
        }
        linkCacheService.cache(CachedLink.from(link));
        log.info("event=link_reused shortCode={} userId={} source={} reactivated={}",
                link.getShortUrl(),
                link.getUser() == null ? null : link.getUser().getId(),
                source,
                reactivated);
        return link;
    }

    private boolean isOwnerNearExpiry(CachedLink snapshot, User requester, Instant now) {
        return requester != null
                && snapshot.userId() != null
                && snapshot.userId().equals(requester.getId())
                && snapshot.expiresAt() != null
                && snapshot.expiresAt().isBefore(now.plus(LinkRefreshService.RENEWAL_WINDOW));
    }

    @Transactional(readOnly = true)
    public Link resolve(String shortUrl) {
        Instant now = Instant.now();

        Optional<LinkCacheService.CacheHit> cached = linkCacheService.getByShortCode(shortUrl);
        if (cached.isPresent()) {
            CachedLink snapshot = cached.get().link();
            if (snapshot.isExpired(now)) {
                log.debug("event=link_expired shortCode={} source=cache", shortUrl);
                linkCacheService.evict(snapshot);
                throw new LinkExpiredException("Short URL has expired.");
            }
            handleCacheHit(snapshot, cached.get().ttl());
            log.debug("event=link_resolved shortCode={} source=cache", shortUrl);
            return snapshot.toLink();
        }

        Link link = linkRepository.findByShortUrl(shortUrl)
                .orElseThrow(() -> {
                    log.debug("event=link_not_found shortCode={}", shortUrl);
                    return new LinkNotFoundException("Short URL not found.");
                });

        if (link.getExpiresAt() != null && !link.getExpiresAt().isAfter(now)) {
            log.debug("event=link_expired shortCode={} source=db", shortUrl);
            throw new LinkExpiredException("Short URL has expired.");
        }

        linkCacheService.cache(CachedLink.from(link));
        log.debug("event=link_resolved shortCode={} source=db", shortUrl);
        return link;
    }

    @Transactional(readOnly = true)
    public List<Link> findByUserId(Long userId) {
        return linkRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public void deleteOwnedLink(String shortCode, User user) {
        Link link = linkRepository.findByShortUrl(shortCode)
                .orElseThrow(() -> new LinkNotFoundException("Short URL not found."));
        if (link.getUser() == null || !link.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only delete your own links.");
        }
        String longUrl = link.getLongUrl();
        String code = link.getShortUrl();
        linkRepository.delete(link);
        linkRepository.flush();
        linkCacheService.evictOnDelete(longUrl, code);
        log.info("event=link_deleted shortCode={} userId={}", code, user.getId());
    }

    private void handleCacheHit(CachedLink snapshot, Duration ttl) {
        linkCacheService.incrementHits(snapshot.shortCode());
        if (ttl.compareTo(LinkCacheService.NEAR_EXPIRY_THRESHOLD) < 0) {
            linkRefreshService.refreshAsync(snapshot);
        }
    }

    private String generateShortCode() {
        StringBuilder code = new StringBuilder(SHORT_CODE_LENGTH);
        for (int i = 0; i < SHORT_CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
