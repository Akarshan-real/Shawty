package io.github.akarshanreal.shawty.logging;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Shared MDC keys and helpers for propagating logging context across
 * servlet requests, async stages, and background tasks.
 */
public final class LogContext {

    public static final String REQUEST_ID = "requestId";
    public static final String USER_ID = "userId";

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String REQUEST_ID_ATTRIBUTE = LogContext.class.getName() + ".requestId";
    public static final String USER_ID_ATTRIBUTE = LogContext.class.getName() + ".userId";
    public static final String REQUEST_START_ATTRIBUTE = LogContext.class.getName() + ".requestStartNanos";
    public static final String REQUEST_LOGGED_ATTRIBUTE = LogContext.class.getName() + ".requestLogged";

    private LogContext() {
    }

    public static void setUserId(Long userId) {
        if (userId == null) {
            return;
        }

        String value = String.valueOf(userId);
        MDC.put(USER_ID, value);

        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();

        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            HttpServletRequest request = servletAttributes.getRequest();
            request.setAttribute(USER_ID_ATTRIBUTE, value);
        }
    }

    public static Map<String, String> capture() {
        Map<String, String> context = MDC.getCopyOfContextMap();
        return context == null ? Map.of() : context;
    }

    public static void setContext(Map<String, String> context) {
        MDC.clear();
        if (context != null && !context.isEmpty()) {
            MDC.setContextMap(context);
        }
    }

    public static void restore(Map<String, String> previous) {
        MDC.clear();
        if (previous != null && !previous.isEmpty()) {
            MDC.setContextMap(previous);
        }
    }

    public static <T> T callWith(Map<String, String> context, Supplier<T> supplier) {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        setContext(context);
        try {
            return supplier.get();
        } finally {
            restore(previous);
        }
    }

    public static void runWith(Map<String, String> context, Runnable runnable) {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        setContext(context);
        try {
            runnable.run();
        } finally {
            restore(previous);
        }
    }
}
