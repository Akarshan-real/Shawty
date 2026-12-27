package io.github.akarshanreal.shawty.logging;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Ensures every request has a request ID in MDC and echoes it as X-Request-Id.
 * Registered for REQUEST, ASYNC, and ERROR dispatches so async completions keep
 * the same correlation ID. Never logs headers or request bodies.
 */
public class RequestIdFilter implements Filter {

    private static final Pattern VALID_REQUEST_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String requestId = (String) httpRequest.getAttribute(LogContext.REQUEST_ID_ATTRIBUTE);
        if (requestId == null) {
            requestId = resolveRequestId(httpRequest.getHeader(LogContext.REQUEST_ID_HEADER));
            httpRequest.setAttribute(LogContext.REQUEST_ID_ATTRIBUTE, requestId);
        }

        if (!httpResponse.isCommitted()) {
            httpResponse.setHeader(LogContext.REQUEST_ID_HEADER, requestId);
        }

        Map<String, String> previous = MDC.getCopyOfContextMap();
        MDC.put(LogContext.REQUEST_ID, requestId);
        Object userId = httpRequest.getAttribute(LogContext.USER_ID_ATTRIBUTE);
        if (userId != null) {
            MDC.put(LogContext.USER_ID, String.valueOf(userId));
        }

        try {
            chain.doFilter(request, response);
        } finally {
            LogContext.restore(previous);
        }
    }

    private String resolveRequestId(String incoming) {
        if (incoming != null) {
            String trimmed = incoming.trim();
            if (VALID_REQUEST_ID.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return UUID.randomUUID().toString();
    }
}
