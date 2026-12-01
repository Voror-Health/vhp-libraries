package org.voror.common.auth;

public record RetryPolicy(
    int maxAttempts,
    long backoffBaseMs,
    long backoffMaxMs
) {
    public static RetryPolicy defaults() {
        return new RetryPolicy(3, 1000, 30000);
    }

    public long backoffForAttempt(int attempt) {
        long delay = backoffBaseMs * (1L << attempt);
        return Math.min(delay, backoffMaxMs);
    }
}
