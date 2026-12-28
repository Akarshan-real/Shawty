package io.github.akarshanreal.shawty.config;

import io.github.akarshanreal.shawty.services.WorkerEmailService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkerPropertiesTest {

    @Test
    void switchesUrlsBasedOnProdBooleanWhenExplicitOverridesAreBlank() {
        WorkerProperties props = new WorkerProperties(
                "",
                "http://localhost:8787",
                "https://worker-shawty.leshgo.win",
                "secret-value",
                "",
                "http://localhost:8080",
                "https://api-shawty.leshgo.win"
        );

        WorkerEmailService devService = new WorkerEmailService(props, new ObjectMapper(), false);
        assertTrue(devService.isConfigured());
        assertEquals("http://localhost:8080", devService.publicBaseUrl());
        assertEquals("http://localhost:8787", props.resolvedUrl(false));

        WorkerEmailService prodService = new WorkerEmailService(props, new ObjectMapper(), true);
        assertTrue(prodService.isConfigured());
        assertEquals("https://api-shawty.leshgo.win", prodService.publicBaseUrl());
        assertEquals("https://worker-shawty.leshgo.win", props.resolvedUrl(true));
    }

    @Test
    void explicitUrlOverridesTakePrecedenceOverProdToggle() {
        WorkerProperties props = new WorkerProperties(
                "https://custom-worker.example/",
                "http://localhost:8787",
                "https://worker-shawty.leshgo.win",
                "secret-value",
                "https://custom-api.example/",
                "http://localhost:8080",
                "https://api-shawty.leshgo.win"
        );

        WorkerEmailService devService = new WorkerEmailService(props, new ObjectMapper(), false);
        assertEquals("https://custom-api.example", devService.publicBaseUrl());
        assertEquals("https://custom-worker.example/", props.resolvedUrl(false));
    }
}
