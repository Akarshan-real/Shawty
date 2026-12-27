package io.github.akarshanreal.shawty.dtos;

import io.github.akarshanreal.shawty.enums.Pfp;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(min = 4, max = 64, message = "Username must be between 4 and 64 characters.")
        String username,

        @Email(message = "Not a valid email.")
        @Size(max = 255, message = "Email must be at most 255 characters.")
        String email,

        Pfp pfp
) {
}
