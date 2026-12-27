package io.github.akarshanreal.shawty.logging;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;

import java.io.IOException;

/**
 * Logs one concise access line per completed request. Paths/query strings are
 * limited to the URI path (never query params), and bodies/headers are never logged.
 * Successful health checks and admin log fetches are excluded to avoid noise and
 * feedback loops.
 */
@Slf4j
public class RequestLoggingFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        DispatcherType dispatcherType = httpRequest.getDispatcherType();

        if (dispatcherType == DispatcherType.REQUEST) {
            httpRequest.setAttribute(LogContext.REQUEST_START_ATTRIBUTE, System.nanoTime());
        }

        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException ex) {
            log.error("event=request_failed method={} path={}",
                    httpRequest.getMethod(), httpRequest.getRequestURI(), ex);
            throw ex;
        } finally {
            boolean asyncStarted = httpRequest.isAsyncStarted();
            if (!asyncStarted
                    || dispatcherType == DispatcherType.ASYNC
                    || dispatcherType == DispatcherType.ERROR) {
                logIfNeeded(httpRequest, httpResponse);
            }
        }
    }

    private void logIfNeeded(HttpServletRequest request, HttpServletResponse response) {
        if (request.getAttribute(LogContext.REQUEST_LOGGED_ATTRIBUTE) != null) {
            return;
        }
        request.setAttribute(LogContext.REQUEST_LOGGED_ATTRIBUTE, Boolean.TRUE);

        String path = request.getRequestURI();
        int status = response.getStatus();

        boolean adminLogs = path.equals("/api/admin/logs") || path.startsWith("/api/admin/logs/");
        boolean health = path.equals("/api/health") || path.startsWith("/api/health/")
                || path.equals("/actuator/health") || path.startsWith("/actuator/health/");
        if (adminLogs || (health && status < 400)) {
            return;
        }

        Object startAttribute = request.getAttribute(LogContext.REQUEST_START_ATTRIBUTE);
        long startNanos = startAttribute instanceof Long value ? value : System.nanoTime();
        long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;

        Object userIdAttribute = request.getAttribute(LogContext.USER_ID_ATTRIBUTE);
        String userId = userIdAttribute != null ? String.valueOf(userIdAttribute) : MDC.get(LogContext.USER_ID);

        log.info("event=http_request method={} path={} status={} durationMs={} userId={}",
                request.getMethod(), path, status, durationMs, userId == null ? "-" : userId);
    }
}
