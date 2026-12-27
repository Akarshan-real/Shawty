package io.github.akarshanreal.shawty.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Not a valid email.")
        @Size(max = 255, message = "Email must be at most 255 characters.")
        String email
) {
}
