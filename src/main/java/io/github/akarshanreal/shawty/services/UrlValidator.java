package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.enums.UrlCheckMethod;
import io.github.akarshanreal.shawty.exceptions.InvalidUrlException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

@Slf4j
@Component
public class UrlValidator {

    private static final int MIN_URL_LENGTH = 4;
    private static final int MAX_URL_LENGTH = 2000;
    private static final int MAX_REDIRECTS = 5;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(CONNECT_TIMEOUT)
            .build();


    public CompletableFuture<String> normalizeAndValidate(String rawUrl) {
        String trimmed = rawUrl == null ? "" : rawUrl.trim();

        if (trimmed.length() < MIN_URL_LENGTH || trimmed.length() > MAX_URL_LENGTH) {
            return CompletableFuture.failedFuture(
                    new InvalidUrlException("URL must be between 4 and 2000 characters."));
        }

        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            return CompletableFuture.failedFuture(new InvalidUrlException("URL is not valid."));
        }

        if (!isHttp(uri) || uri.getHost() == null) {
            return CompletableFuture.failedFuture(
                    new InvalidUrlException("URL must be an absolute http or https URL."));
        }

        URI normalized = normalize(uri);

        return checkAvailability(normalized, UrlCheckMethod.HEAD, 0, true)
                .handle((ignored, ex) -> {
                    if (ex != null) {
                        Throwable cause = unwrap(ex);

                        if (cause instanceof InvalidUrlException invalidUrl) {
                            log.debug("event=url_validation_failed reason={}", invalidUrl.getMessage());
                            throw new InvalidUrlException(invalidUrl.getMessage());
                        }
                        if (cause instanceof HttpTimeoutException) {
                            log.debug("event=url_validation_failed reason=timeout");
                            throw new InvalidUrlException("URL request timed out.");
                        }

                        log.debug("event=url_validation_failed reason={} error={}",
                                "unreachable", cause.getClass().getSimpleName());
                        throw new InvalidUrlException("URL could not be reached.");
                    }

                    return normalized.toString();
                });
    }

    /**
     * Background renewal check: succeeds when the URL ends with any status below 500
     * (4xx is accepted here, unlike the strict validation done when shortening).
     */
    public CompletableFuture<Boolean> isAlive(String url) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            return CompletableFuture.completedFuture(false);
        }

        if (!isHttp(uri) || uri.getHost() == null) {
            return CompletableFuture.completedFuture(false);
        }

        return checkAvailability(uri, UrlCheckMethod.GET, 0, false)
                .handle((ignored, ex) -> ex == null);
    }

    private CompletableFuture<Void> checkAvailability(
            URI uri, UrlCheckMethod method, int redirectCount, boolean require2xx) {
        if (!isHttp(uri) || uri.getHost() == null) {
            return CompletableFuture.failedFuture(
                    new InvalidUrlException("URL must be an absolute http or https URL."));
        }

        try {
            ensurePublicHost(uri.getHost());
        } catch (InvalidUrlException e) {
            return CompletableFuture.failedFuture(e);
        }

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(uri)
                    .timeout(REQUEST_TIMEOUT)
                    .method(method.name(), HttpRequest.BodyPublishers.noBody())
                    .build();
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(new InvalidUrlException("URL is not valid."));
        }

        return HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenCompose(response -> {
                    int status = response.statusCode();

                    if (status >= 300 && status < 400) {
                        if (redirectCount >= MAX_REDIRECTS) {
                            return CompletableFuture.failedFuture(
                                    new InvalidUrlException("URL redirected too many times."));
                        }
                        Optional<String> location = response.headers().firstValue("Location");
                        if (location.isEmpty()) {
                            return CompletableFuture.failedFuture(
                                    new InvalidUrlException("URL returned a redirect without a Location header."));
                        }
                        URI next;
                        try {
                            next = uri.resolve(location.get().trim());
                        } catch (IllegalArgumentException e) {
                            return CompletableFuture.failedFuture(
                                    new InvalidUrlException("URL redirected to an invalid location."));
                        }
                        // Every redirect target goes through scheme + public-IP checks again.
                        log.debug("event=url_redirect hop={} host={}",
                                redirectCount + 1, next.getHost() == null ? "-" : next.getHost());
                        return checkAvailability(next, method, redirectCount + 1, require2xx);
                    }

                    // Some servers do not implement HEAD; retry the final URL with GET.
                    if (method == UrlCheckMethod.HEAD && (status < 200 || status >= 300)) {
                        return checkAvailability(uri, UrlCheckMethod.GET, redirectCount, require2xx);
                    }

                    boolean success = require2xx
                            ? status >= 200 && status < 300
                            : status < 500;

                    if (success) {
                        return CompletableFuture.<Void>completedFuture(null);
                    }

                    return CompletableFuture.failedFuture(
                            new InvalidUrlException("URL returned HTTP " + status + "."));
                });
    }

    private URI normalize(URI uri) {
        URI dotNormalized = uri.normalize();

        String scheme = dotNormalized.getScheme().toLowerCase(Locale.ROOT);
        String host = dotNormalized.getHost().toLowerCase(Locale.ROOT);

        int port = dotNormalized.getPort();

        if ((scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443)) {
            port = -1;
        }

        StringBuilder normalized = new StringBuilder();
        normalized.append(scheme).append("://");

        if (dotNormalized.getRawUserInfo() != null) {
            normalized.append(dotNormalized.getRawUserInfo()).append('@');
        }

        if (host.contains(":") && !host.startsWith("[")) {
            normalized.append('[').append(host).append(']');
        } else {
            normalized.append(host);
        }

        if (port != -1) {
            normalized.append(':').append(port);
        }

        String path = dotNormalized.getRawPath();
        normalized.append(path == null || path.isEmpty() ? "/" : path);

        if (dotNormalized.getRawQuery() != null) {
            normalized.append('?').append(dotNormalized.getRawQuery());
        }
        if (dotNormalized.getRawFragment() != null) {
            normalized.append('#').append(dotNormalized.getRawFragment());
        }

        return URI.create(normalized.toString());
    }

    private void ensurePublicHost(String host) {
        String bareHost = host.startsWith("[") && host.endsWith("]")
                ? host.substring(1, host.length() - 1)
                : host;

        String lowerHost = bareHost.toLowerCase(Locale.ROOT);
        if (lowerHost.equals("localhost") || lowerHost.endsWith(".localhost")) {
            log.warn("event=url_blocked reason=private_host host={}", lowerHost);
            throw new InvalidUrlException("URL points to a private or internal address.");
        }

        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(bareHost);
        } catch (UnknownHostException e) {
            log.debug("event=url_host_unresolved host={}", lowerHost);
            throw new InvalidUrlException("URL host could not be resolved.");
        }

        for (InetAddress address : addresses) {
            if (isBlockedAddress(address)) {
                log.warn("event=url_blocked reason=private_address host={}", lowerHost);
                throw new InvalidUrlException("URL points to a private or internal address.");
            }
        }
    }

    private boolean isBlockedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }

        byte[] bytes = address.getAddress();

        if (address instanceof Inet4Address) {
            int first = bytes[0] & 0xFF;
            int second = bytes[1] & 0xFF;
            return first == 0
                    || first == 10
                    || first == 127
                    || (first == 100 && second >= 64 && second <= 127)   // 100.64.0.0/10 (CGNAT)
                    || (first == 169 && second == 254)                  // 169.254.0.0/16
                    || (first == 172 && second >= 16 && second <= 31)   // 172.16.0.0/12
                    || (first == 192 && second == 168)                  // 192.168.0.0/16
                    || (first == 198 && (second == 18 || second == 19)) // 198.18.0.0/15
                    || first >= 224;                                    // multicast / reserved / broadcast
        }

        if (address instanceof Inet6Address) {
            int first = bytes[0] & 0xFF;
            int second = bytes[1] & 0xFF;
            if ((first & 0xFE) == 0xFC) {                               // fc00::/7 unique local
                return true;
            }
            if (first == 0xFE && (second & 0xC0) == 0x80) {             // fe80::/10 link local
                return true;
            }
            if (first == 0x20 && second == 0x01 && bytes[2] == 0x0D && (bytes[3] & 0xFF) == 0xB8) {
                return true;                                            // 2001:db8::/32 documentation
            }
        }

        return false;
    }

    private boolean isHttp(URI uri) {
        String scheme = uri.getScheme();

        return scheme != null
                && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"));
    }

    private Throwable unwrap(Throwable throwable) {
        Throwable cause = throwable;

        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }

        return cause;
    }
}
