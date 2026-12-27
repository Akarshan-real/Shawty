package io.github.akarshanreal.shawty.controllers;

import io.github.akarshanreal.shawty.config.OpenApiConfig;
import io.github.akarshanreal.shawty.dtos.ApiError;
import io.github.akarshanreal.shawty.dtos.LinkResponse;
import io.github.akarshanreal.shawty.dtos.ShortenLinkRequest;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.models.User;
import io.github.akarshanreal.shawty.services.JwtService;
import io.github.akarshanreal.shawty.services.LinkService;
import io.github.akarshanreal.shawty.services.UrlValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Tag(name = "Links", description = "Guest and authenticated URL shortening")
@RestController
@RequiredArgsConstructor
public class LinkController {

    private final LinkService linkService;
    private final JwtService jwtService;
    private final UrlValidator urlValidator;

    /**
     * Anonymous shortening (no JWT required).
     */
    @Operation(summary = "Shorten a URL anonymously", description = "Validates the target URL asynchronously (2xx + SSRF-safe) and returns a 4-character Base62 short link.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Short link created or reused"),
            @ApiResponse(responseCode = "400", description = "Invalid, blocked, or unreachable URL", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Request timed out", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/api/links")
    public CompletableFuture<ResponseEntity<LinkResponse>> shorten(@Valid @RequestBody ShortenLinkRequest request) {
        String baseUrl = currentBaseUrl();

        return urlValidator.normalizeAndValidate(request.longUrl())
                .thenApply(longUrl -> {
                    Link link = linkService.shortenForGuest(longUrl);
                    return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(link, baseUrl));
                });
    }

    /**
     * Shortening for the authenticated user (user resolved from the JWT).
     */
    @Operation(summary = "Shorten a URL for the signed-in user", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Short link created or reused"),
            @ApiResponse(responseCode = "400", description = "Invalid, blocked, or unreachable URL", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Request timed out", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/api/me/links")
    public CompletableFuture<ResponseEntity<LinkResponse>> shortenForCurrentUser(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShortenLinkRequest request) {
        User user = jwtService.resolveUser(jwt);
        String baseUrl = currentBaseUrl();

        return urlValidator.normalizeAndValidate(request.longUrl())
                .thenApply(longUrl -> {
                    Link link = linkService.shorten(longUrl, user);
                    return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(link, baseUrl));
                });
    }

    @Operation(summary = "List links created by the signed-in user", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User's links ordered newest first"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/api/me/links")
    public List<LinkResponse> listMyLinks(@AuthenticationPrincipal Jwt jwt) {
        User user = jwtService.resolveUser(jwt);
        String baseUrl = currentBaseUrl();
        return linkService.findByUserId(user.getId()).stream()
                .map(link -> toResponse(link, baseUrl))
                .toList();
    }

    @Operation(summary = "Delete a link owned by the signed-in user", security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Link deleted"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Cannot delete another user's link", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Short URL not found", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @DeleteMapping("/api/me/links/{shortCode}")
    public ResponseEntity<Void> deleteMyLink(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String shortCode) {
        User user = jwtService.resolveUser(jwt);
        linkService.deleteOwnedLink(shortCode, user);
        return ResponseEntity.noContent().build();
    }

    private String currentBaseUrl() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    private LinkResponse toResponse(Link link, String baseUrl) {
        String fullShortUrl = baseUrl + "/" + link.getShortUrl();
        Long userId = link.getUser() == null ? null : link.getUser().getId();

        return new LinkResponse(
                link.getId(),
                link.getShortUrl(),
                fullShortUrl,
                link.getLongUrl(),
                userId,
                link.getCreatedAt(),
                link.getExpiresAt()
        );
    }
}
