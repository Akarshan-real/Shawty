package io.github.akarshanreal.shawty.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        Boolean enabled,
        String clientIpHeader,
        Policies policies
) {

    public RateLimitProperties {
        if (enabled == null) {
            enabled = Boolean.TRUE;
        }
        if (clientIpHeader == null) {
            clientIpHeader = "";
        }
        if (policies == null) {
            policies = new Policies(null, null, null, null, null, null, null, null, null);
        }
    }

    public boolean isEnabled() {
        return Boolean.TRUE.equals(enabled);
    }

    public record Policies(
            Policy guestShorten,
            Policy userShorten,
            Policy userLinks,
            Policy register,
            Policy login,
            Policy refresh,
            Policy redirect,
            Policy admin,
            Policy otp
    ) {

        public Policies {
            guestShorten = defaultIfNull(guestShorten, 20, Duration.ofMinutes(1));
            userShorten = defaultIfNull(userShorten, 60, Duration.ofMinutes(1));
            userLinks = defaultIfNull(userLinks, 120, Duration.ofMinutes(1));
            register = defaultIfNull(register, 5, Duration.ofMinutes(15));
            login = defaultIfNull(login, 10, Duration.ofMinutes(15));
            refresh = defaultIfNull(refresh, 20, Duration.ofMinutes(15));
            redirect = defaultIfNull(redirect, 300, Duration.ofMinutes(1));
            admin = defaultIfNull(admin, 60, Duration.ofMinutes(1));
            otp = defaultIfNull(otp, 5, Duration.ofMinutes(15));
        }

        private static Policy defaultIfNull(Policy policy, long limit, Duration window) {
            if (policy == null) {
                return new Policy(limit, window);
            }
            long safeLimit = policy.limit() > 0 ? policy.limit() : limit;
            Duration safeWindow = policy.window() != null && !policy.window().isNegative() && !policy.window().isZero()
                    ? policy.window()
                    : window;
            return new Policy(safeLimit, safeWindow);
        }
    }

    public record Policy(long limit, Duration window) {
    }
}
