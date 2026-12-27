package io.github.akarshanreal.shawty.cache;

import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.models.User;

import java.time.Instant;

public record CachedLink(
        Long id,
        String shortCode,
        String longUrl,
        Long userId,
        Instant createdAt,
        Instant expiresAt
) {

    public static CachedLink from(Link link) {
        Long userId = link.getUser() == null ? null : link.getUser().getId();

        return new CachedLink(
                link.getId(),
                link.getShortUrl(),
                link.getLongUrl(),
                userId,
                link.getCreatedAt(),
                link.getExpiresAt()
        );
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    public Link toLink() {
        User user = userId == null ? null : User.builder().id(userId).build();

        return Link.builder()
                .id(id)
                .shortUrl(shortCode)
                .longUrl(longUrl)
                .user(user)
                .createdAt(createdAt)
                .expiresAt(expiresAt)
                .build();
    }
}
