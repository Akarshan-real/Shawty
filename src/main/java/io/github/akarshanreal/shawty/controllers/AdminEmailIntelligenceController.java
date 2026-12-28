package io.github.akarshanreal.shawty.controllers;

import io.github.akarshanreal.shawty.config.OpenApiConfig;
import io.github.akarshanreal.shawty.dtos.ApiError;
import io.github.akarshanreal.shawty.dtos.EmailIntelligenceResult;
import io.github.akarshanreal.shawty.services.AbstractEmailIntelligenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin", description = "Admin-only operations (requires ROLE_ADMIN)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminEmailIntelligenceController {

    private final AbstractEmailIntelligenceService emailIntelligenceService;

    @Operation(
            summary = "Inspect email reputation and deliverability via Abstract Email Intelligence",
            description = "Server-side lookup against Abstract Email Reputation v1. Requires ADMIN role."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Email intelligence result"),
            @ApiResponse(responseCode = "400", description = "Invalid email parameter", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "ADMIN role required", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "503", description = "Email intelligence provider unconfigured, rate-limited, timed out, or unavailable", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/email-intelligence")
    public EmailIntelligenceResult inspectEmail(
            @Parameter(description = "Email address to inspect", example = "press@figma.com")
            @RequestParam String email) {
        return emailIntelligenceService.inspect(email);
    }
}
