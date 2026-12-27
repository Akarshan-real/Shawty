package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.cache.LinkCacheService;
import io.github.akarshanreal.shawty.enums.EmailReason;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.repositories.LinkRepository;
import io.github.akarshanreal.shawty.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Periodically checks for:
 * 1. Users registered >= 24 hours ago with 0 links (ENCOURAGE_FIRST_LINK),
 * 2. User-owned links expiring within 12 hours with <= 5 hits (LINKS_EXPIRING_SOON).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationScheduler {

    private static final Duration ONBOARDING_DELAY = Duration.ofHours(24);

    private final UserRepository userRepository;
    private final LinkRepository linkRepository;
    private final LinkCacheService linkCacheService;
    private final WorkerEmailService workerEmailService;

    @Scheduled(fixedDelayString = "${app.worker.notification-poll-interval:30m}")
    @Transactional
    public void runNotifications() {
        if (!workerEmailService.isConfigured()) {
            return;
        }

        Instant now = Instant.now();
        processOnboardingNudges(now);
        processExpiringLinks(now);
    }

    void processOnboardingNudges(Instant now) {
        List<User> eligible = userRepository.findUsersEligibleForOnboardingNudge(now.minus(ONBOARDING_DELAY));
        for (User user : eligible) {
            boolean sent = workerEmailService.sendSync(
                    user.getEmail(), user.getUsername(), EmailReason.ENCOURAGE_FIRST_LINK, null);
            if (sent) {
                user.setOnboardingNudgeSentAt(now);
                userRepository.save(user);
            }
        }
    }

    void processExpiringLinks(Instant now) {
        Instant threshold = now.plus(LinkRefreshService.RENEWAL_WINDOW);
        List<Link> candidates = linkRepository.findLinksExpiringSoon(now, threshold);
        if (candidates.isEmpty()) {
            return;
        }

        // Only notify for links that do NOT qualify for automatic hot-link renewal (hits <= 5).
        Map<User, List<Link>> byUser = candidates.stream()
                .filter(link -> linkCacheService.getHits(link.getShortUrl()) <= LinkRefreshService.HOT_HIT_THRESHOLD)
                .collect(Collectors.groupingBy(Link::getUser));

        String baseUrl = workerEmailService.publicBaseUrl();
        for (Map.Entry<User, List<Link>> entry : byUser.entrySet()) {
            User user = entry.getKey();
            List<Link> userLinks = entry.getValue();
            List<WorkerEmailService.ExpiringLinkPayload> payload = userLinks.stream()
                    .map(link -> new WorkerEmailService.ExpiringLinkPayload(
                            link.getShortUrl(),
                            baseUrl + "/" + link.getShortUrl(),
                            link.getLongUrl(),
                            link.getExpiresAt()))
                    .toList();

            boolean sent = workerEmailService.sendSync(
                    user.getEmail(), user.getUsername(), EmailReason.LINKS_EXPIRING_SOON, payload);
            if (sent) {
                userLinks.forEach(link -> link.setExpiryNotifiedAt(now));
                linkRepository.saveAll(userLinks);
            }
        }
    }
}
