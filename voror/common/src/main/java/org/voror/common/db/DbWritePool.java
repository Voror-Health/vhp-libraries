package org.voror.common.db;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dedicated worker pool that serializes database access through a bounded number of threads.
 * 
 * Calling threads submit DB work to this pool rather than executing queries directly.
 * This caps concurrent DB connections regardless of how many virtual threads or platform
 * threads are trying to access the database simultaneously.
 * 
 * Usage:
 *   DbWritePool.execute("audit", () -> {
 *       try (Connection conn = DataSourceManager.getConnection("audit")) {
 *           // do SQL
 *       }
 *   });
 *   
 *   String result = DbWritePool.execute("audit", () -> {
 *       try (Connection conn = DataSourceManager.getConnection("audit")) {
 *           // do SQL and return value
 *       }
 *   });
 */
public class DbWritePool {

    private static final Logger LOG = LoggerFactory.getLogger(DbWritePool.class);

    private static final Map<String, PoolExecutor> pools = new ConcurrentHashMap<>();

    /**
     * Initialize a write pool for a given database pool name.
     * 
     * @param poolName   the DataSourceManager pool name (e.g., "audit", "admin", "primary")
     * @param workers    number of worker threads (should match or be slightly less than HikariCP maxPoolSize)
     * @param queueSize  max queued tasks before blocking (0 = unbounded)
     */
    public static void initialize(String poolName, int workers, int queueSize) {
        PoolExecutor existing = pools.get(poolName);
        if (existing != null && !existing.isShutdown()) {
            return; // already initialized
        }

        ExecutorService executor;
        if (queueSize > 0) {
            executor = new ThreadPoolExecutor(
                workers, workers,
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(queueSize),
                r -> {
                    Thread t = new Thread(r, "DbWritePool-" + poolName);
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy() // backpressure: caller runs if queue full
            );
        } else {
            executor = Executors.newFixedThreadPool(workers, r -> {
                Thread t = new Thread(r, "DbWritePool-" + poolName);
                t.setDaemon(true);
                return t;
            });
        }

        pools.put(poolName, new PoolExecutor(executor));
        LOG.info("DbWritePool initialized: {} (workers={}, queue={})", poolName, workers, queueSize);
    }

    /**
     * Execute a DB operation synchronously (blocks until complete).
     */
    public static void execute(String poolName, Runnable task) {
        execute(poolName, () -> {
            task.run();
            return null;
        });
    }

    /**
     * Execute a DB operation that returns a value (blocks until complete).
     */
    public static <T> T execute(String poolName, DbSupplier<T> task) {
        PoolExecutor pool = pools.get(poolName);
        if (pool == null) {
            // No pool configured — execute inline (legacy behavior)
            try {
                return task.get();
            } catch (Exception e) {
                throw new RuntimeException("DbWritePool operation failed", e);
            }
        }
        return pool.execute(task);
    }

    /**
     * Execute a DB operation asynchronously (returns future).
     */
    public static <T> CompletableFuture<T> submit(String poolName, DbSupplier<T> task) {
        PoolExecutor pool = pools.get(poolName);
        if (pool == null) {
            // No pool configured — execute inline
            try {
                return CompletableFuture.completedFuture(task.get());
            } catch (Exception e) {
                return CompletableFuture.failedFuture(e);
            }
        }
        return pool.submit(task);
    }

    /**
     * Shut down all pools gracefully.
     */
    public static void shutdown() {
        pools.values().forEach(PoolExecutor::shutdown);
        pools.clear();
    }

    /**
     * Shut down a specific pool.
     */
    public static void shutdown(String poolName) {
        PoolExecutor pool = pools.remove(poolName);
        if (pool != null) {
            pool.shutdown();
        }
    }

    /**
     * Functional interface for DB operations that may throw exceptions.
     */
    @FunctionalInterface
    public interface DbSupplier<T> {
        T get() throws Exception;
    }

    private static class PoolExecutor {
        private final ExecutorService executor;
        private final AtomicInteger activeTasks = new AtomicInteger();
        private final AtomicInteger queuedTasks = new AtomicInteger();

        PoolExecutor(ExecutorService executor) {
            this.executor = executor;
        }

        <T> T execute(DbSupplier<T> task) {
            queuedTasks.incrementAndGet();
            try {
                Future<T> future = executor.submit(() -> {
                    activeTasks.incrementAndGet();
                    try {
                        return task.get();
                    } finally {
                        activeTasks.decrementAndGet();
                    }
                });
                try {
                    return future.get();
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof RuntimeException re) {
                        throw re;
                    }
                    throw new RuntimeException("DbWritePool operation failed", cause);
                } finally {
                    queuedTasks.decrementAndGet();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                queuedTasks.decrementAndGet();
                throw new RuntimeException("DbWritePool operation interrupted", e);
            }
        }

        <T> CompletableFuture<T> submit(DbSupplier<T> task) {
            return CompletableFuture.supplyAsync(() -> {
                activeTasks.incrementAndGet();
                try {
                    return task.get();
                } catch (Exception e) {
                    throw new CompletionException(e);
                } finally {
                    activeTasks.decrementAndGet();
                }
            }, executor);
        }

        void shutdown() {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        boolean isShutdown() {
            return executor.isShutdown();
        }

        public int getActiveTasks() {
            return activeTasks.get();
        }

        public int getQueuedTasks() {
            return queuedTasks.get();
        }
    }
}
