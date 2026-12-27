package io.github.akarshanreal.shawty.dtos;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(
        @NotBlank(message = "Refresh token is required.")
        String refreshToken
) {
}
