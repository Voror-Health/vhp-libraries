package org.voror.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class SessionManager {

    private static final Logger log = LoggerFactory.getLogger(SessionManager.class);

    private final EndeavourSecurityClient client;
    private final AuthConfig config;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    private volatile String sessionId;
    private volatile Instant lastRefreshTime;

    public SessionManager(AuthConfig config) {
        this.config = config;
        this.client = new EndeavourSecurityClient(config);
    }

    public void start() throws AuthException {
        log.info("Starting SessionManager, authenticating with Voror Security gateway at {}",
                config.gatewayHost());

        withRetry(() -> {
            TokenResponse response = client.machineLogin(config.clientId(), config.clientSecret());
            lock.writeLock().lock();
            try {
                sessionId = response.sessionId();
                lastRefreshTime = Instant.now();
                log.info("Session established: {} (user: {})", sessionId, response.user().username());
            } finally {
                lock.writeLock().unlock();
            }
        });

        log.info("SessionManager started successfully");
    }

    public String getSessionId() throws AuthException {
        lock.readLock().lock();
        try {
            if (sessionId == null) {
                throw new AuthException(AuthException.ErrorCode.SESSION_EXPIRED,
                        "Session not established. Call start() first.");
            }

            if (shouldRefresh()) {
                lock.readLock().unlock();
                refreshSession();
                lock.readLock().lock();
            }

            return sessionId;
        } finally {
            lock.readLock().unlock();
        }
    }

    public void refreshSession() throws AuthException {
        log.info("Refreshing session");
        withRetry(() -> {
            TokenResponse response = client.machineLogin(config.clientId(), config.clientSecret());
            lock.writeLock().lock();
            try {
                sessionId = response.sessionId();
                lastRefreshTime = Instant.now();
                log.info("Session refreshed: {}", sessionId);
            } finally {
                lock.writeLock().unlock();
            }
        });
    }

    public boolean isSessionValid() throws AuthException {
        String id;
        lock.readLock().lock();
        try {
            id = sessionId;
        } finally {
            lock.readLock().unlock();
        }

        if (id == null) return false;
        return client.introspect(id);
    }

    public UserInfo getUser() throws AuthException {
        return client.getUser(getSessionId());
    }

    public void stop() {
        String id;
        lock.readLock().lock();
        try {
            id = sessionId;
        } finally {
            lock.readLock().unlock();
        }

        if (id != null) {
            try {
                client.logout(id);
                log.info("Session {} logged out", id);
            } catch (AuthException e) {
                log.warn("Logout failed (non-critical)", e);
            }
        }

        lock.writeLock().lock();
        try {
            sessionId = null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private boolean shouldRefresh() {
        if (lastRefreshTime == null) return true;
        long elapsedMinutes = Duration.between(lastRefreshTime, Instant.now()).toMinutes();
        return elapsedMinutes >= config.sessionTtlMinutes();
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
