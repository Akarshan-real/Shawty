package io.github.akarshanreal.shawty.dtos;

public record OtpSentResponse(
        String message,
        long expiresInSeconds,
        long resendAfterSeconds
) {
}
