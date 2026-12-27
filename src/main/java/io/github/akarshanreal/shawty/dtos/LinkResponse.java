package io.github.akarshanreal.shawty.dtos;

import java.time.Instant;

public record LinkResponse(
        Long id,
        String shortCode,
        String shortUrl,
        String longUrl,
        Long userId,
        Instant createdAt,
        Instant expiresAt
) {
}
