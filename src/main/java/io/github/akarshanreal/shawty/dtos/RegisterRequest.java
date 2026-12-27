package io.github.akarshanreal.shawty.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Username is required.")
        @Size(min = 4, max = 64, message = "Username must be between 4 and 64 characters.")
        String username,

        @NotBlank(message = "Email is required.")
        @Email(message = "Not a valid email.")
        @Size(max = 255, message = "Email must be at most 255 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @Size(min = 6, max = 16, message = "Password must be between 6 and 16 characters.")
        String password
) {
}
