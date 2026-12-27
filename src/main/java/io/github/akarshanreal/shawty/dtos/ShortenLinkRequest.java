package io.github.akarshanreal.shawty.dtos;

import jakarta.validation.constraints.NotBlank;

public record ShortenLinkRequest(
        @NotBlank(message = "URL is required.")
        String longUrl
) {
}
