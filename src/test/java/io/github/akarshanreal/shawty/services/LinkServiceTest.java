package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.cache.CachedLink;
import io.github.akarshanreal.shawty.cache.LinkCacheService;
import io.github.akarshanreal.shawty.exceptions.LinkExpiredException;
import io.github.akarshanreal.shawty.exceptions.LinkNotFoundException;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LinkServiceTest {

    @Mock
    private LinkRepository linkRepository;
    @Mock
    private LinkCacheService linkCacheService;
    @Mock
    private LinkRefreshService linkRefreshService;

    @InjectMocks
    private LinkService linkService;

    @Test
    void shortenCreatesFourCharCodeOnCacheAndDbMiss() {
        when(linkCacheService.getByLongUrl("https://example.com/")).thenReturn(Optional.empty());
        when(linkRepository.findByLongUrl("https://example.com/")).thenReturn(Optional.empty());
        when(linkRepository.existsByShortUrl(anyString())).thenReturn(false);
        when(linkRepository.saveAndFlush(any(Link.class))).thenAnswer(inv -> {
            Link link = inv.getArgument(0);
            link.setId(10L);
            return link;
        });

        Link created = linkService.shortenForGuest("https://example.com/");

        assertTrue(created.getShortUrl().matches("[0-9A-Za-z]{4}"));
        assertNotNull(created.getExpiresAt());
        verify(linkCacheService).cache(any(CachedLink.class));
    }

    @Test
    void shortenHandlesConcurrentInsertRaceByReReadingExistingRow() {
        Link winner = Link.builder()
                .id(15L)
                .longUrl("https://example.com/race")
                .shortUrl("aB3x")
                .expiresAt(Instant.now().plus(Duration.ofDays(7)))
                .build();

        when(linkCacheService.getByLongUrl("https://example.com/race")).thenReturn(Optional.empty());
        when(linkRepository.findByLongUrl("https://example.com/race"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(winner));
        when(linkRepository.existsByShortUrl(anyString())).thenReturn(false);
        when(linkRepository.saveAndFlush(any(Link.class)))
                .thenThrow(new DataIntegrityViolationException("uk_links_long_url"));

        Link result = linkService.shortenForGuest("https://example.com/race");

        assertEquals("aB3x", result.getShortUrl());
        verify(linkCacheService).cache(any(CachedLink.class));
    }

    @Test
    void resolveTriggersAsyncRefreshNearExpiryAndThrowsOnExpiredOrMissing() {
        CachedLink nearExpiry = new CachedLink(
                1L, "Ab12", "https://example.com/", null,
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(6)));
        when(linkCacheService.getByShortCode("Ab12"))
                .thenReturn(Optional.of(new LinkCacheService.CacheHit(nearExpiry, Duration.ofMinutes(2))));

        Link resolved = linkService.resolve("Ab12");
        assertEquals("https://example.com/", resolved.getLongUrl());
        verify(linkCacheService).incrementHits("Ab12");
        verify(linkRefreshService).refreshAsync(nearExpiry);

        CachedLink expiredSnapshot = new CachedLink(
                2L, "Dead", "https://dead.example/", null,
                Instant.now().minus(Duration.ofDays(8)),
                Instant.now().minus(Duration.ofMinutes(1)));
        when(linkCacheService.getByShortCode("Dead"))
                .thenReturn(Optional.of(new LinkCacheService.CacheHit(expiredSnapshot, Duration.ofMinutes(10))));

        assertThrows(LinkExpiredException.class, () -> linkService.resolve("Dead"));
        verify(linkCacheService).evict(expiredSnapshot);

        when(linkCacheService.getByShortCode("None")).thenReturn(Optional.empty());
        when(linkRepository.findByShortUrl("None")).thenReturn(Optional.empty());
        assertThrows(LinkNotFoundException.class, () -> linkService.resolve("None"));
        verify(linkCacheService, never()).cache(any());
    }

    @Test
    void ownerResubmittingWithinTwelveHoursResetsExpiryToSevenDays() {
        User owner = User.builder().id(5L).username("owner").build();
        Instant soon = Instant.now().plus(Duration.ofHours(3));
        CachedLink snapshot = new CachedLink(
                20L, "Own1", "https://example.com/own", 5L,
                Instant.now().minus(Duration.ofDays(6)), soon);
        Link dbLink = Link.builder()
                .id(20L).shortUrl("Own1").longUrl("https://example.com/own")
                .user(owner).expiresAt(soon).expiryNotifiedAt(Instant.now().minus(Duration.ofHours(1)))
                .build();

        when(linkCacheService.getByLongUrl("https://example.com/own"))
                .thenReturn(Optional.of(new LinkCacheService.CacheHit(snapshot, Duration.ofMinutes(20))));
        when(linkRepository.findByLongUrl("https://example.com/own")).thenReturn(Optional.of(dbLink));
        when(linkRepository.save(any(Link.class))).thenAnswer(inv -> inv.getArgument(0));

        Link renewed = linkService.shorten("https://example.com/own", owner);

        assertTrue(renewed.getExpiresAt().isAfter(Instant.now().plus(Duration.ofDays(6))));
        assertEquals(null, renewed.getExpiryNotifiedAt());
        verify(linkRepository).save(dbLink);
        verify(linkCacheService).cache(any(CachedLink.class));
    }

    @Test
    void deleteOwnedLinkEnforcesOwnershipAndEvictsCache() {
        User owner = User.builder().id(5L).username("owner").build();
        User stranger = User.builder().id(9L).username("stranger").build();
        Link link = Link.builder()
                .id(30L).shortUrl("Del1").longUrl("https://example.com/del")
                .user(owner).expiresAt(Instant.now().plus(Duration.ofDays(3)))
                .build();

        when(linkRepository.findByShortUrl("Del1")).thenReturn(Optional.of(link));
        assertThrows(AccessDeniedException.class, () -> linkService.deleteOwnedLink("Del1", stranger));
        verify(linkRepository, never()).delete(any());

        linkService.deleteOwnedLink("Del1", owner);
        verify(linkRepository).delete(link);
        verify(linkRepository).flush();
        verify(linkCacheService).evictOnDelete("https://example.com/del", "Del1");

        when(linkRepository.findByShortUrl("Miss")).thenReturn(Optional.empty());
        assertThrows(LinkNotFoundException.class, () -> linkService.deleteOwnedLink("Miss", owner));
    }
}
