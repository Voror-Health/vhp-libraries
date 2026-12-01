package org.voror.common.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class CasdoorSessionManager {

    private static final Logger log = LoggerFactory.getLogger(CasdoorSessionManager.class);

    private final CasdoorClient client;
    private final CasdoorAuthConfig config;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    private volatile String accessToken;
    private volatile String refreshToken;
    private volatile Instant tokenExpiry;
    private volatile UserInfo user;

    public CasdoorSessionManager(CasdoorAuthConfig config) {
        this.config = config;
        this.client = new CasdoorClient(config);
    }

    public void start() throws AuthException {
        log.info("Starting CasdoorSessionManager, authenticating with Casdoor at {}",
                config.casdoorEndpoint());

        withRetry(() -> {
            OAuthToken token;
            if (config.usePasswordGrant()) {
                log.info("Authenticating via password grant as user: {}", config.username());
                token = client.passwordGrant(config.username(), config.password(),
                        config.clientId(), config.clientSecret());
            } else {
                token = client.acquireToken(config.clientId(), config.clientSecret());
            }
            lock.writeLock().lock();
            try {
                accessToken = token.accessToken();
                refreshToken = token.refreshToken();
                tokenExpiry = Instant.now().plusSeconds(token.expiresIn());
                user = client.decodeJwtClaims(token.accessToken());
                log.info("Auth established (user: {})", user.username());
            } finally {
                lock.writeLock().unlock();
            }
        });

        log.info("CasdoorSessionManager started successfully");
    }

    public String getAccessToken() throws AuthException {
        lock.readLock().lock();
        try {
            if (accessToken == null) {
                throw new AuthException(AuthException.ErrorCode.TOKEN_EXPIRED,
                        "Token not established. Call start() first.");
            }

            if (isTokenExpired()) {
                lock.readLock().unlock();
                refreshTokens();
                lock.readLock().lock();
            }

            return accessToken;
        } finally {
            lock.readLock().unlock();
        }
    }

    public void refreshTokens() throws AuthException {
        log.info("Refreshing access token");
        withRetry(() -> {
            String currentRefreshToken;
            lock.readLock().lock();
            try {
                currentRefreshToken = refreshToken;
            } finally {
                lock.readLock().unlock();
            }

            OAuthToken token;
            try {
                token = client.refreshToken(currentRefreshToken, config.clientId(), config.clientSecret());
            } catch (AuthException e) {
                if (e.getErrorCode() == AuthException.ErrorCode.TOKEN_EXPIRED) {
                    if (config.usePasswordGrant()) {
                        log.warn("Refresh token expired, re-authenticating via password grant");
                        token = client.passwordGrant(config.username(), config.password(),
                                config.clientId(), config.clientSecret());
                    } else {
                        log.warn("Refresh token expired, re-authenticating with client_credentials");
                        token = client.acquireToken(config.clientId(), config.clientSecret());
                    }
                } else {
                    throw e;
                }
            }

            lock.writeLock().lock();
            try {
                accessToken = token.accessToken();
                refreshToken = token.refreshToken();
                tokenExpiry = Instant.now().plusSeconds(token.expiresIn());
                user = client.decodeJwtClaims(token.accessToken());
                log.info("Token refreshed (expires in {}s)", token.expiresIn());
            } finally {
                lock.writeLock().unlock();
            }
        });
    }

    public boolean isTokenValid() throws AuthException {
        String token;
        lock.readLock().lock();
        try {
            token = accessToken;
        } finally {
            lock.readLock().unlock();
        }

        if (token == null) return false;
        return client.introspectToken(token);
    }

    public UserInfo getUser() {
        lock.readLock().lock();
        try {
            return user;
        } finally {
            lock.readLock().unlock();
        }
    }

    public void stop() {
        String token;
        lock.readLock().lock();
        try {
            token = accessToken;
        } finally {
            lock.readLock().unlock();
        }

        if (token != null) {
            try {
                client.revokeToken(token);
                log.info("Token revoked");
            } catch (Exception e) {
                log.warn("Token revocation failed (non-critical)", e);
            }
        }

        lock.writeLock().lock();
        try {
            accessToken = null;
            refreshToken = null;
            tokenExpiry = null;
            user = null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private boolean isTokenExpired() {
        if (tokenExpiry == null) return true;
        return Instant.now().isAfter(tokenExpiry);
    }

    private void withRetry(RunnableThrows operation) throws AuthException {
        RetryPolicy policy = config.retryPolicy();
        AuthException lastException = null;

        for (int attempt = 0; attempt < policy.maxAttempts(); attempt++) {
            try {
                operation.run();
                return;
            } catch (AuthException e) {
                lastException = e;

                if (e.getErrorCode() == AuthException.ErrorCode.INVALID_CREDENTIALS) {
                    throw e;
                }

                if (attempt < policy.maxAttempts() - 1) {
                    long delay = policy.backoffForAttempt(attempt);
                    log.warn("Auth attempt {} failed: {}. Retrying in {}ms...",
                            attempt + 1, e.getMessage(), delay);
                    try {
                        Thread.sleep(delay);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new AuthException(AuthException.ErrorCode.UNKNOWN,
                                "Auth retry interrupted", ie);
                    }
                }
            }
        }

        throw lastException;
    }

    @FunctionalInterface
    private interface RunnableThrows {
        void run() throws AuthException;
    }
}
