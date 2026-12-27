package io.github.akarshanreal.shawty.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Not a valid email.")
        @Size(max = 255, message = "Email must be at most 255 characters.")
        String email,

        @NotBlank(message = "Verification code is required.")
        @Pattern(regexp = "\\d{6}", message = "Verification code must be 6 digits.")
        String otp,

        @NotBlank(message = "New password is required.")
        @Size(min = 6, max = 16, message = "Password must be between 6 and 16 characters.")
        String newPassword
) {
}
