package io.github.akarshanreal.shawty.services;

import io.github.akarshanreal.shawty.exceptions.InvalidUrlException;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlValidatorTest {

    private final UrlValidator urlValidator = new UrlValidator();

    @Test
    void rejectsTooShortOrTooLongUrls() {
        InvalidUrlException shortEx = assertInvalid("a.b");
        assertTrue(shortEx.getMessage().contains("4 and 2000"));

        String longUrl = "https://example.com/" + "a".repeat(2000);
        InvalidUrlException longEx = assertInvalid(longUrl);
        assertTrue(longEx.getMessage().contains("4 and 2000"));
    }

    @Test
    void rejectsNonHttpSchemesAndMissingHost() {
        InvalidUrlException ftpEx = assertInvalid("ftp://example.com/file");
        assertTrue(ftpEx.getMessage().contains("http or https"));

        InvalidUrlException relativeEx = assertInvalid("/just/a/path");
        assertTrue(relativeEx.getMessage().contains("http or https"));
    }

    @Test
    void blocksLocalhostAndPrivateIpTargets() {
        assertBlocked("http://localhost:8080/test");
        assertBlocked("https://sub.localhost/test");
        assertBlocked("http://127.0.0.1:8080/test");
        assertBlocked("http://10.0.0.1/internal");
        assertBlocked("http://169.254.169.254/latest/meta-data/");
        assertBlocked("http://192.168.1.1/admin");
        assertBlocked("http://172.16.0.10/status");
        assertBlocked("http://100.64.0.1/cgnat");
        assertBlocked("http://[::1]:8080/test");
        assertBlocked("http://[fc00::1]/test");
        assertBlocked("http://[fe80::1]/test");
    }

    @Test
    void isAliveReturnsFalseForInvalidOrPrivateUrls() {
        assertTrue(!urlValidator.isAlive("not a url").join());
        assertTrue(!urlValidator.isAlive("http://127.0.0.1:8080/health").join());
    }

    private void assertBlocked(String url) {
        InvalidUrlException ex = assertInvalid(url);
        assertTrue(ex.getMessage().contains("private or internal"), "Unexpected message: " + ex.getMessage());
    }

    private InvalidUrlException assertInvalid(String url) {
        CompletionException ex = assertThrows(CompletionException.class,
                () -> urlValidator.normalizeAndValidate(url).join());
        assertInstanceOf(InvalidUrlException.class, ex.getCause());
        return (InvalidUrlException) ex.getCause();
    }
}
