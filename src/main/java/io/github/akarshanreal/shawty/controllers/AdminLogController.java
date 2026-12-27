package io.github.akarshanreal.shawty.controllers;

import io.github.akarshanreal.shawty.config.OpenApiConfig;
import io.github.akarshanreal.shawty.dtos.ApiError;
import io.github.akarshanreal.shawty.dtos.LogFileResponse;
import io.github.akarshanreal.shawty.services.LogFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "Admin", description = "Admin-only log viewer endpoints (requires ROLE_ADMIN)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminLogController {

    private final LogFileService logFileService;

    @Operation(summary = "Read recent JSON Lines from rotating log files")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recent log lines per fixed file (newest file first)"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "ADMIN role required", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/logs")
    public List<LogFileResponse> getLogs(
            @Parameter(description = "Maximum number of trailing lines per file (clamped 1-5000)")
            @RequestParam(defaultValue = "1000") int limit) {
        return logFileService.readRecent(limit);
    }

    @Operation(summary = "Download or display a single raw log file")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Raw log file content", content = @Content(mediaType = "text/plain", schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "ADMIN role required", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Log file not found or not allowed", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/logs/{fileName}")
    public ResponseEntity<byte[]> getLogFile(
            @Parameter(description = "Allowed filename: shawty.log, shawty.1.log, or shawty.2.log", example = "shawty.log")
            @PathVariable String fileName) {
        LogFileService.LogFileContent file = logFileService.readRaw(fileName);

        ContentDisposition disposition = ContentDisposition.inline()
                .filename(file.name(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .lastModified(file.lastModified())
                .body(file.content());
    }
}
