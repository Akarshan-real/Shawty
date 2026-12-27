package io.github.akarshanreal.shawty.controllers;

import io.github.akarshanreal.shawty.config.OpenApiConfig;
import io.github.akarshanreal.shawty.dtos.ApiError;
import io.github.akarshanreal.shawty.dtos.AuthResponse;
import io.github.akarshanreal.shawty.dtos.ChangePasswordRequest;
import io.github.akarshanreal.shawty.dtos.DeleteAccountRequest;
import io.github.akarshanreal.shawty.dtos.LoginRequest;
import io.github.akarshanreal.shawty.dtos.OtpSentResponse;
import io.github.akarshanreal.shawty.dtos.RegisterRequest;
import io.github.akarshanreal.shawty.dtos.UpdateProfileRequest;
import io.github.akarshanreal.shawty.dtos.UserResponse;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.services.JwtService;
import io.github.akarshanreal.shawty.services.OtpService;
import io.github.akarshanreal.shawty.services.RateLimitService;
import io.github.akarshanreal.shawty.services.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Tag(name = "Users", description = "User registration, login, and profile endpoints")
@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final JwtService jwtService;
    private final RateLimitService rateLimitService;

    @Operation(summary = "Register a new user account", description = "Creates a user account and returns access + refresh JWTs.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "User registered"),
            @ApiResponse(responseCode = "400", description = "Validation error", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Username or email already exists", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/api/users/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request.username(), request.email(), request.password());

        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/users/{id}")
                .buildAndExpand(user.getId())
                .toUri();

        return ResponseEntity.created(location).body(jwtService.issueTokens(user));
    }

    @Operation(summary = "Log in with username or email", description = "Authenticates credentials and returns access + refresh JWTs.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login succeeded"),
            @ApiResponse(responseCode = "400", description = "Validation error", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Invalid credentials", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/api/users/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        rateLimitService.checkLoginAccount(request.usernameOrEmail(), response);
        User user = userService.authenticate(request.usernameOrEmail(), request.password());
        return jwtService.issueTokens(user);
    }

    @Operation(summary = "Get current user's profile", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User profile"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Cannot access another user's profile", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/api/users/{id}")
    public UserResponse getUser(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        User currentUser = jwtService.resolveUser(jwt);
        if (!currentUser.getId().equals(id)) {
            throw new AccessDeniedException("You can only access your own profile.");
        }
        return UserResponse.from(currentUser);
    }

    @Operation(summary = "Get the signed-in user's profile", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User profile"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/api/me")
    public UserResponse getMe(@AuthenticationPrincipal Jwt jwt) {
        return UserResponse.from(jwtService.resolveUser(jwt));
    }

    @Operation(summary = "Update the signed-in user's profile", description = "Updates username, email, and/or pfp and returns refreshed tokens.", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile updated"),
            @ApiResponse(responseCode = "400", description = "Validation error", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Username or email already exists", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping("/api/me")
    public AuthResponse updateProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        User currentUser = jwtService.resolveUser(jwt);
        User updated = userService.updateProfile(currentUser, request.username(), request.email(), request.pfp());
        return jwtService.issueTokens(updated);
    }

    @Operation(summary = "Change the signed-in user's password", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Password updated"),
            @ApiResponse(responseCode = "400", description = "Validation error", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Invalid access token or incorrect current password", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PutMapping("/api/me/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request) {
        User currentUser = jwtService.resolveUser(jwt);
        userService.changePassword(currentUser, request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Send an account deletion verification code to the signed-in user's email", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Verification code sent"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit or resend cooldown exceeded", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Verification service unavailable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/api/me/delete-otp")
    public ResponseEntity<OtpSentResponse> requestDeleteOtp(@AuthenticationPrincipal Jwt jwt) {
        User currentUser = jwtService.resolveUser(jwt);
        userService.requestAccountDeleteOtp(currentUser);
        return ResponseEntity.accepted().body(new OtpSentResponse(
                "Verification code sent to your registered email.",
                OtpService.OTP_TTL.toSeconds(),
                OtpService.RESEND_COOLDOWN.toSeconds()));
    }

    @Operation(summary = "Delete the signed-in user's account after OTP verification", description = "Deletes the account while leaving existing short links active anonymously and evicting affected cache entries.", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Account deleted"),
            @ApiResponse(responseCode = "400", description = "Invalid or expired verification code", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Verification service unavailable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @DeleteMapping("/api/me")
    public ResponseEntity<Void> deleteMe(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody DeleteAccountRequest request) {
        User currentUser = jwtService.resolveUser(jwt);
        userService.deleteAccount(currentUser, request.otp());
        return ResponseEntity.noContent().build();
    }
}
