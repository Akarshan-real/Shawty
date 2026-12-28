package io.github.akarshanreal.shawty.config;

import io.github.akarshanreal.shawty.services.RateLimitService;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.regex.Pattern;

/**
 * Applies endpoint rate limits after Spring Security has populated the JWT
 * principal, skipping async/error re-dispatches and excluded operational paths.
 */
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Pattern SHORT_CODE_PATH = Pattern.compile("^/[0-9A-Za-z]{4}$");

    private final RateLimitService rateLimitService;
    private final RateLimitProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!properties.isEnabled() || request.getDispatcherType() != DispatcherType.REQUEST) {
            return true;
        }

        String method = request.getMethod();
        String path = request.getRequestURI();

        if (isExcluded(path)) {
            return true;
        }

        RateLimitProperties.Policies policies = properties.policies();

        if ("POST".equals(method) && "/api/links".equals(path)) {
            rateLimitService.enforce("guest_shorten", "ip",
                    rateLimitService.resolveClientIp(request), policies.guestShorten(), response);
            return true;
        }
        if ("POST".equals(method) && "/api/me/links".equals(path)) {
            rateLimitService.enforce("user_shorten", "user",
                    resolveUserSubject(request), policies.userShorten(), response);
            return true;
        }
        if ("GET".equals(method) && "/api/me/links".equals(path)) {
            rateLimitService.enforce("user_links", "user",
                    resolveUserSubject(request), policies.userLinks(), response);
            return true;
        }
        if ("GET".equals(method) && "/api/me".equals(path)) {
            rateLimitService.enforce("user_profile_read", "user",
                    resolveUserSubject(request), policies.userLinks(), response);
            return true;
        }
        if ("PATCH".equals(method) && "/api/me".equals(path)) {
            rateLimitService.enforce("user_profile_write", "user",
                    resolveUserSubject(request), policies.userShorten(), response);
            return true;
        }
        if ("PUT".equals(method) && "/api/me/password".equals(path)) {
            rateLimitService.enforce("user_password", "user",
                    resolveUserSubject(request), policies.userShorten(), response);
            return true;
        }
        if ("DELETE".equals(method) && path.startsWith("/api/me/links/")) {
            rateLimitService.enforce("user_link_delete", "user",
                    resolveUserSubject(request), policies.userShorten(), response);
            return true;
        }
        if ("POST".equals(method) && "/api/users/register".equals(path)) {
            rateLimitService.enforce("register", "ip",
                    rateLimitService.resolveClientIp(request), policies.register(), response);
            return true;
        }
        if ("POST".equals(method) && "/api/users/login".equals(path)) {
            rateLimitService.enforce("login_ip", "ip",
                    rateLimitService.resolveClientIp(request), policies.login(), response);
            return true;
        }
        if ("POST".equals(method) && "/api/auth/refresh".equals(path)) {
            rateLimitService.enforce("refresh", "ip",
                    rateLimitService.resolveClientIp(request), policies.refresh(), response);
            return true;
        }
        if ("POST".equals(method) && "/api/auth/forgot-password".equals(path)) {
            rateLimitService.enforce("forgot_password", "ip",
                    rateLimitService.resolveClientIp(request), policies.otp(), response);
            return true;
        }
        if ("POST".equals(method) && "/api/auth/verify-reset-otp".equals(path)) {
            rateLimitService.enforce("verify_reset_otp", "ip",
                    rateLimitService.resolveClientIp(request), policies.otp(), response);
            return true;
        }
        if ("POST".equals(method) && "/api/auth/reset-password".equals(path)) {
            rateLimitService.enforce("reset_password", "ip",
                    rateLimitService.resolveClientIp(request), policies.otp(), response);
            return true;
        }
        if ("POST".equals(method) && "/api/me/delete-otp".equals(path)) {
            rateLimitService.enforce("delete_otp", "user",
                    resolveUserSubject(request), policies.otp(), response);
            return true;
        }
        if ("DELETE".equals(method) && "/api/me".equals(path)) {
            rateLimitService.enforce("account_delete", "user",
                    resolveUserSubject(request), policies.otp(), response);
            return true;
        }
        if ("GET".equals(method) && (path.equals("/api/admin") || path.startsWith("/api/admin/"))) {
            rateLimitService.enforce("admin", "user",
                    resolveUserSubject(request), policies.admin(), response);
            return true;
        }
        if ("GET".equals(method) && SHORT_CODE_PATH.matcher(path).matches()) {
            rateLimitService.enforce("redirect", "ip",
                    rateLimitService.resolveClientIp(request), policies.redirect(), response);
        }

        return true;
    }

    private boolean isExcluded(String path) {
        return path.equals("/api/health") || path.startsWith("/api/health/")
                || path.equals("/actuator/health") || path.startsWith("/actuator/health/")
                || path.equals("/swagger-ui.html") || path.startsWith("/swagger-ui/")
                || path.equals("/v3/api-docs") || path.equals("/v3/api-docs.yaml")
                || path.startsWith("/v3/api-docs/")
                || path.equals("/error");
    }

    private String resolveUserSubject(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String subject = jwt.getSubject();
            if (subject != null && !subject.isBlank()) {
                return subject;
            }
        }
        return rateLimitService.resolveClientIp(request);
    }
}
