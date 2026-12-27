package io.github.akarshanreal.shawty.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.endpoint.ApiVersion;
import org.springframework.boot.actuate.endpoint.SecurityContext;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;
import org.springframework.boot.actuate.endpoint.web.WebServerNamespace;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpointWebExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Health", description = "Public health and probe endpoints")
@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class PublicController {

    private final HealthEndpointWebExtension healthEndpointWebExtension;

    @Operation(summary = "Overall application health (PostgreSQL + Redis)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "All dependencies are UP"),
            @ApiResponse(responseCode = "503", description = "PostgreSQL or Redis is DOWN")
    })
    @GetMapping
    public ResponseEntity<HealthDescriptor> health() {
        return toResponse(healthEndpointWebExtension.health(
                ApiVersion.V3, WebServerNamespace.SERVER, SecurityContext.NONE));
    }

    @Operation(summary = "Liveness probe")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Application is live"),
            @ApiResponse(responseCode = "503", description = "Application liveness failed")
    })
    @GetMapping("/liveness")
    public ResponseEntity<HealthDescriptor> liveness() {
        return toResponse(healthEndpointWebExtension.health(
                ApiVersion.V3, WebServerNamespace.SERVER, SecurityContext.NONE, "liveness"));
    }

    @Operation(summary = "Readiness probe")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Application is ready"),
            @ApiResponse(responseCode = "503", description = "Application is not ready")
    })
    @GetMapping("/readiness")
    public ResponseEntity<HealthDescriptor> readiness() {
        return toResponse(healthEndpointWebExtension.health(
                ApiVersion.V3, WebServerNamespace.SERVER, SecurityContext.NONE, "readiness"));
    }

    private ResponseEntity<HealthDescriptor> toResponse(WebEndpointResponse<HealthDescriptor> response) {
        return ResponseEntity.status(response.getStatus()).body(response.getBody());
    }
}
