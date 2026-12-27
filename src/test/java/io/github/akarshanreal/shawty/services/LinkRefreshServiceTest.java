package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.cache.CachedLink;
import io.github.akarshanreal.shawty.cache.LinkCacheService;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LinkRefreshServiceTest {

    @Mock
    private LinkRepository linkRepository;
    @Mock
    private LinkCacheService linkCacheService;
    @Mock
    private UrlValidator urlValidator;

    @InjectMocks
    private LinkRefreshService linkRefreshService;

    @Test
    void renewsHotHealthyLinkWithinWindowAndRespectsFiveHitThreshold() {
        Instant soon = Instant.now().plus(Duration.ofHours(2));
        CachedLink snapshot = new CachedLink(1L, "Hot1", "https://example.com/", null,
                Instant.now().minus(Duration.ofDays(6)), soon);
        Link dbLink = Link.builder().id(1L).shortUrl("Hot1").longUrl("https://example.com/").expiresAt(soon).build();

        when(linkCacheService.tryAcquireRefreshLock("Hot1")).thenReturn(true);
        when(urlValidator.isAlive("https://example.com/")).thenReturn(CompletableFuture.completedFuture(true));
        when(linkRepository.findByShortUrl("Hot1")).thenReturn(Optional.of(dbLink));
        when(linkCacheService.getHits("Hot1")).thenReturn(6L);
        when(linkRepository.save(any(Link.class))).thenAnswer(inv -> inv.getArgument(0));

        linkRefreshService.refreshAsync(snapshot);

        assertTrue(dbLink.getExpiresAt().isAfter(Instant.now().plus(Duration.ofDays(6))));
        verify(linkRepository).save(dbLink);
        verify(linkCacheService).cache(any(CachedLink.class));
        verify(linkCacheService).releaseRefreshLock("Hot1");
    }

    @Test
    void doesNotRenewWhenHitsAreExactlyFive() {
        Instant soon = Instant.now().plus(Duration.ofHours(2));
        CachedLink snapshot = new CachedLink(2L, "Warm", "https://example.com/", null,
                Instant.now().minus(Duration.ofDays(6)), soon);
        Link dbLink = Link.builder().id(2L).shortUrl("Warm").longUrl("https://example.com/").expiresAt(soon).build();

        when(linkCacheService.tryAcquireRefreshLock("Warm")).thenReturn(true);
        when(urlValidator.isAlive("https://example.com/")).thenReturn(CompletableFuture.completedFuture(true));
        when(linkRepository.findByShortUrl("Warm")).thenReturn(Optional.of(dbLink));
        when(linkCacheService.getHits("Warm")).thenReturn(5L);

        linkRefreshService.refreshAsync(snapshot);

        verify(linkRepository, never()).save(any());
        verify(linkCacheService).cache(any(CachedLink.class));
        verify(linkCacheService).releaseRefreshLock("Warm");
    }

    @Test
    void marksUnhealthyLinkExpiredAndEvictsCache() {
        Instant future = Instant.now().plus(Duration.ofDays(3));
        CachedLink snapshot = new CachedLink(3L, "Dead", "https://dead.example/", null,
                Instant.now().minus(Duration.ofDays(4)), future);
        Link dbLink = Link.builder().id(3L).shortUrl("Dead").longUrl("https://dead.example/").expiresAt(future).build();

        when(linkCacheService.tryAcquireRefreshLock("Dead")).thenReturn(true);
        when(urlValidator.isAlive("https://dead.example/")).thenReturn(CompletableFuture.completedFuture(false));
        when(linkRepository.findByShortUrl("Dead")).thenReturn(Optional.of(dbLink));

        linkRefreshService.refreshAsync(snapshot);

        assertTrue(!dbLink.getExpiresAt().isAfter(Instant.now().plusSeconds(1)));
        verify(linkRepository).save(dbLink);
        verify(linkCacheService).evict(snapshot);
        verify(linkCacheService).releaseRefreshLock("Dead");
    }
}
