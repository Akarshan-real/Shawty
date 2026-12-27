package io.github.akarshanreal.shawty.exceptions;

import lombok.Getter;

@Getter
public class RateLimitExceededException extends RuntimeException {

    private final long limit;
    private final long remaining;
    private final long resetEpochSeconds;
    private final long retryAfterSeconds;

    public RateLimitExceededException(long limit,
                                      long remaining,
                                      long resetEpochSeconds,
                                      long retryAfterSeconds) {
        this("Too many requests. Please try again later.", limit, remaining, resetEpochSeconds, retryAfterSeconds);
    }

    public RateLimitExceededException(String message,
                                      long limit,
                                      long remaining,
                                      long resetEpochSeconds,
                                      long retryAfterSeconds) {
        super(message);
        this.limit = limit;
        this.remaining = remaining;
        this.resetEpochSeconds = resetEpochSeconds;
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
