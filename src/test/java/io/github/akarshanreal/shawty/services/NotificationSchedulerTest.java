package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.cache.LinkCacheService;
import io.github.akarshanreal.shawty.enums.EmailReason;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import io.github.akarshanreal.shawty.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationSchedulerTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private LinkRepository linkRepository;
    @Mock
    private LinkCacheService linkCacheService;
    @Mock
    private WorkerEmailService workerEmailService;

    @InjectMocks
    private NotificationScheduler scheduler;

    @Test
    void sendsOnboardingNudgeAndExpiringSoonForLowHitLinksOnly() {
        Instant now = Instant.now();
        User idleUser = User.builder().id(1L).username("idle").email("idle@example.com").build();
        User linkOwner = User.builder().id(2L).username("owner").email("owner@example.com").build();

        Link lowTraffic = Link.builder()
                .id(10L).shortUrl("Low1").longUrl("https://low.example/")
                .user(linkOwner).expiresAt(now.plus(Duration.ofHours(6))).build();
        Link hotTraffic = Link.builder()
                .id(11L).shortUrl("Hot1").longUrl("https://hot.example/")
                .user(linkOwner).expiresAt(now.plus(Duration.ofHours(6))).build();

        when(workerEmailService.isConfigured()).thenReturn(true);
        when(workerEmailService.publicBaseUrl()).thenReturn("https://api-shawty.leshgo.win");
        when(userRepository.findUsersEligibleForOnboardingNudge(any())).thenReturn(List.of(idleUser));
        when(workerEmailService.sendSync("idle@example.com", "idle", EmailReason.ENCOURAGE_FIRST_LINK, null))
                .thenReturn(true);

        when(linkRepository.findLinksExpiringSoon(any(), any())).thenReturn(List.of(lowTraffic, hotTraffic));
        when(linkCacheService.getHits("Low1")).thenReturn(3L);
        when(linkCacheService.getHits("Hot1")).thenReturn(8L);
        when(workerEmailService.sendSync(
                eq("owner@example.com"),
                eq("owner"),
                eq(EmailReason.LINKS_EXPIRING_SOON),
                argThat(links -> links != null && links.size() == 1 && "Low1".equals(links.get(0).shortCode()))))
                .thenReturn(true);

        scheduler.runNotifications();

        assertNotNull(idleUser.getOnboardingNudgeSentAt());
        verify(userRepository).save(idleUser);
        assertNotNull(lowTraffic.getExpiryNotifiedAt());
        assertNull(hotTraffic.getExpiryNotifiedAt());
        verify(linkRepository).saveAll(List.of(lowTraffic));
    }
}
