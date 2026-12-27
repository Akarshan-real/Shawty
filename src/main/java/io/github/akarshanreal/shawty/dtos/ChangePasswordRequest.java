package io.github.akarshanreal.shawty.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required.")
        String currentPassword,

        @NotBlank(message = "New password is required.")
        @Size(min = 6, max = 16, message = "Password must be between 6 and 16 characters.")
        String newPassword
) {
}
