package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.config.AbstractEmailProperties;
import io.github.akarshanreal.shawty.dtos.EmailIntelligenceResult;
import io.github.akarshanreal.shawty.exceptions.InvalidRequestException;
import io.github.akarshanreal.shawty.exceptions.ServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AbstractEmailIntelligenceServiceTest {

    private static final String TEST_API_KEY = "test-abstract-api-key";

    @Mock
    private HttpClient httpClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private AbstractEmailIntelligenceService createService(String apiKey) {
        return new AbstractEmailIntelligenceService(
                new AbstractEmailProperties(apiKey, AbstractEmailProperties.DEFAULT_BASE_URL),
                objectMapper,
                httpClient
        );
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> mockResponse(int statusCode, String body) {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(statusCode);
        if (body != null) {
            when(response.body()).thenReturn(body);
        }
        return response;
    }

    @Test
    void inspectParsesSuccessResponseWithTenSecondTimeout() throws Exception {
        AbstractEmailIntelligenceService service = createService(TEST_API_KEY);
        String json = """
                {
                  "email_address": "press@figma.com",
                  "email_deliverability": {
                    "status": "deliverable",
                    "status_detail": "valid_email",
                    "is_format_valid": true,
                    "is_smtp_valid": true,
                    "is_mx_valid": true
                  },
                  "email_quality": {
                    "score": 0.95,
                    "is_disposable": false,
                    "is_free_email": false,
                    "is_role": true,
                    "is_catchall": false
                  },
                  "email_risk": {
                    "address_risk_status": "low",
                    "domain_risk_status": "low"
                  },
                  "email_sender": {
                    "organization_name": "Figma"
                  },
                  "email_domain": {
                    "domain": "figma.com"
                  }
                }
                """;
        HttpResponse<String> response = mockResponse(200, json);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(response);

        EmailIntelligenceResult result = service.inspect("  Press@Figma.com  ");

        assertEquals("press@figma.com", result.email());
        assertEquals("deliverable", result.deliverabilityStatus());
        assertEquals("valid_email", result.deliverabilityDetail());
        assertEquals(Boolean.TRUE, result.formatValid());
        assertEquals(Boolean.TRUE, result.smtpValid());
        assertEquals(Boolean.TRUE, result.mxValid());
        assertEquals(0.95, result.qualityScore());
        assertEquals(Boolean.FALSE, result.disposable());
        assertEquals(Boolean.FALSE, result.freeEmail());
        assertEquals(Boolean.TRUE, result.roleEmail());
        assertEquals(Boolean.FALSE, result.catchall());
        assertEquals("low", result.addressRiskStatus());
        assertEquals("low", result.domainRiskStatus());
        assertEquals("Figma", result.organizationName());
        assertEquals("figma.com", result.domain());

        ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(requestCaptor.capture(), any());
        HttpRequest sent = requestCaptor.getValue();
        assertEquals(Duration.ofSeconds(10), sent.timeout().orElseThrow());
        assertTrue(sent.uri().getQuery().contains("email=press@figma.com"));
        assertTrue(sent.uri().getQuery().contains("api_key=" + TEST_API_KEY));
    }

    @Test
    void inspectPreservesUnknownAndUnavailableFieldsAsNull() throws Exception {
        AbstractEmailIntelligenceService service = createService(TEST_API_KEY);
        String json = """
                {
                  "email_address": "press@figma.com",
                  "email_deliverability": {
                    "status": "unknown",
                    "is_format_valid": true,
                    "is_smtp_valid": null
                  },
                  "email_quality": {
                    "score": null,
                    "is_disposable": null
                  }
                }
                """;
        HttpResponse<String> response = mockResponse(200, json);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(response);

        EmailIntelligenceResult result = service.inspect("press@figma.com");

        assertEquals("press@figma.com", result.email());
        assertEquals("unknown", result.deliverabilityStatus());
        assertNull(result.deliverabilityDetail());
        assertEquals(Boolean.TRUE, result.formatValid());
        assertNull(result.smtpValid());
        assertNull(result.mxValid());
        assertNull(result.qualityScore());
        assertNull(result.disposable());
        assertNull(result.freeEmail());
        assertNull(result.roleEmail());
        assertNull(result.catchall());
        assertNull(result.addressRiskStatus());
        assertNull(result.domainRiskStatus());
        assertNull(result.organizationName());
        assertNull(result.domain());
    }

    @Test
    void inspectRejectsInvalidEmailsBeforeCallingUpstream() {
        AbstractEmailIntelligenceService service = createService(TEST_API_KEY);

        assertThrows(InvalidRequestException.class, () -> service.inspect(null));
        assertThrows(InvalidRequestException.class, () -> service.inspect("   "));
        assertThrows(InvalidRequestException.class, () -> service.inspect("not-an-email"));
        assertThrows(InvalidRequestException.class, () -> service.inspect("a".repeat(250) + "@figma.com"));

        verifyNoInteractions(httpClient);
    }

    @Test
    void inspectThrowsServiceUnavailableWhenApiKeyMissing() {
        AbstractEmailIntelligenceService service = createService("");

        ServiceUnavailableException ex = assertThrows(
                ServiceUnavailableException.class,
                () -> service.inspect("press@figma.com")
        );

        assertEquals("Email intelligence service is not configured.", ex.getMessage());
        verifyNoInteractions(httpClient);
    }

    @Test
    void inspectHandlesAuthenticationFailureWithoutLeakingKey() throws Exception {
        AbstractEmailIntelligenceService service = createService(TEST_API_KEY);
        HttpResponse<String> response = mockResponse(401, null);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(response);

        ServiceUnavailableException ex = assertThrows(
                ServiceUnavailableException.class,
                () -> service.inspect("press@figma.com")
        );

        assertEquals("Email intelligence authentication failed.", ex.getMessage());
        assertFalse(ex.getMessage().contains(TEST_API_KEY));
    }

    @Test
    void inspectHandlesRateLimitAndTimeoutAndUpstreamErrors() throws Exception {
        AbstractEmailIntelligenceService service = createService(TEST_API_KEY);

        HttpResponse<String> rateLimited = mockResponse(429, null);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(rateLimited);
        assertEquals(
                "Email intelligence rate limit exceeded. Please try again later.",
                assertThrows(ServiceUnavailableException.class, () -> service.inspect("press@figma.com")).getMessage()
        );

        HttpResponse<String> upstreamError = mockResponse(502, null);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(upstreamError);
        assertEquals(
                "Email intelligence service is unavailable.",
                assertThrows(ServiceUnavailableException.class, () -> service.inspect("press@figma.com")).getMessage()
        );

        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new HttpTimeoutException("timed out"));
        assertEquals(
                "Email intelligence request timed out.",
                assertThrows(ServiceUnavailableException.class, () -> service.inspect("press@figma.com")).getMessage()
        );
    }
}
