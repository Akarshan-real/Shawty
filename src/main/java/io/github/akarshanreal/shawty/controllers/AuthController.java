package io.github.akarshanreal.shawty.controllers;

import io.github.akarshanreal.shawty.dtos.ApiError;
import io.github.akarshanreal.shawty.dtos.AuthResponse;
import io.github.akarshanreal.shawty.dtos.ForgotPasswordRequest;
import io.github.akarshanreal.shawty.dtos.OtpSentResponse;
import io.github.akarshanreal.shawty.dtos.RefreshRequest;
import io.github.akarshanreal.shawty.dtos.ResetPasswordRequest;
import io.github.akarshanreal.shawty.dtos.VerifyResetOtpRequest;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.services.JwtService;
import io.github.akarshanreal.shawty.services.OtpService;
import io.github.akarshanreal.shawty.services.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "JWT token refresh and password recovery")
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final JwtService jwtService;
    private final UserService userService;

    @Operation(summary = "Refresh access and refresh tokens", description = "Validates a refresh JWT from the request body and issues a fresh token pair.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tokens refreshed"),
            @ApiResponse(responseCode = "400", description = "Validation error", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Invalid or expired refresh token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        Jwt refreshJwt = jwtService.decodeRefreshToken(request.refreshToken());
        User user = jwtService.resolveUser(refreshJwt);
        AuthResponse response = jwtService.issueTokens(user);
        log.info("event=tokens_refreshed userId={} role={}", user.getId(), user.getRole());
        return response;
    }

    @Operation(summary = "Request a password reset verification code", description = "Emails a 6-digit OTP if an account exists for the provided email. Always returns 202 to avoid account enumeration.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Verification code queued if account exists"),
            @ApiResponse(responseCode = "400", description = "Validation error", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit or resend cooldown exceeded", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Verification service unavailable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/forgot-password")
    public ResponseEntity<OtpSentResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        userService.requestPasswordResetOtp(request.email());
        return ResponseEntity.accepted().body(new OtpSentResponse(
                "If an account exists for that email, a verification code has been sent.",
                OtpService.OTP_TTL.toSeconds(),
                OtpService.RESEND_COOLDOWN.toSeconds()));
    }

    @Operation(summary = "Verify a password reset verification code without consuming it")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Verification code is valid"),
            @ApiResponse(responseCode = "400", description = "Invalid or expired verification code", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Verification service unavailable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/verify-reset-otp")
    public ResponseEntity<Void> verifyResetOtp(@Valid @RequestBody VerifyResetOtpRequest request) {
        userService.verifyPasswordResetOtp(request.email(), request.otp());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Reset password using an emailed verification code")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Password reset"),
            @ApiResponse(responseCode = "400", description = "Invalid input or expired verification code", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Verification service unavailable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPasswordWithOtp(request.email(), request.otp(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
