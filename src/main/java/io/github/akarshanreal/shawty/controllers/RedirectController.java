package io.github.akarshanreal.shawty.controllers;

import io.github.akarshanreal.shawty.dtos.ApiError;
import io.github.akarshanreal.shawty.models.Link;
import io.github.akarshanreal.shawty.services.LinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Tag(name = "Redirects", description = "Short code resolution and HTTP 302 redirects")
@RestController
@RequiredArgsConstructor
public class RedirectController {

    private final LinkService linkService;

    @Operation(summary = "Resolve a 4-character Base62 short code", description = "Looks up the short code in Redis/PostgreSQL and redirects with 302 Found.")
    @ApiResponses({
            @ApiResponse(responseCode = "302", description = "Redirect to original URL",
                    headers = @Header(name = "Location", description = "Destination long URL", schema = @Schema(type = "string", format = "uri"))),
            @ApiResponse(responseCode = "404", description = "Short URL not found", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "410", description = "Short URL expired or marked unhealthy", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{shortUrl:[0-9A-Za-z]{4}}")
    public ResponseEntity<Void> redirect(
            @Parameter(description = "4-character Base62 short code", example = "aB3x")
            @PathVariable String shortUrl) {
        Link link = linkService.resolve(shortUrl);

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(link.getLongUrl()))
                .build();
    }
}
