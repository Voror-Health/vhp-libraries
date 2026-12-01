package org.voror.common.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class ThreadPool {
    private static final Logger LOG = LoggerFactory.getLogger(ThreadPool.class);

    private final ExecutorService threadPool;
    private final AtomicInteger threadPoolQueueSize = new AtomicInteger();
    private final ReentrantLock futuresLock = new ReentrantLock();
    private final Map<Future<?>, Callable<?>> futures = new ConcurrentHashMap<>();
    private final AtomicInteger futureCheckCounter = new AtomicInteger();
    private final int maxQueuedBeforeBlocking;
    private final ReentrantLock isEmptyLock = new ReentrantLock();
    private final Condition isEmptyCondition = isEmptyLock.newCondition();

    public ThreadPool(int threads, int maxQueuedBeforeBlocking) {
        this(threads, maxQueuedBeforeBlocking, null);
    }

    public ThreadPool(int threads, int maxQueuedBeforeBlocking, String poolName) {
        this.threadPool = Executors.newFixedThreadPool(threads, new NamingThreadFactory(poolName));
        this.maxQueuedBeforeBlocking = maxQueuedBeforeBlocking;
    }

    public List<ThreadPoolError> submit(Callable<?> callable) {
        threadPoolQueueSize.incrementAndGet();
        Future<?> future = threadPool.submit(new CallableWrapper(callable));

        try {
            futuresLock.lock();
            futures.put(future, callable);
        } finally {
            futuresLock.unlock();
        }

        while (threadPoolQueueSize.get() >= maxQueuedBeforeBlocking) {
            try {
                Thread.sleep(250);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }

        int counter = futureCheckCounter.incrementAndGet();
        if (counter % 250 == 0) {
            futureCheckCounter.set(0);
            return checkFuturesForErrors(false);
        }
        return new ArrayList<>();
    }

    public List<ThreadPoolError> waitUntilEmpty() {
        try {
            isEmptyLock.lock();
            int attempts = 0;
            while (threadPoolQueueSize.get() > 0) {
                attempts++;
                long delay = Math.min(25L * ((long) attempts / 4 + 1), 500);
                try {
                    isEmptyCondition.await(delay, TimeUnit.MILLISECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        } finally {
            isEmptyLock.unlock();
        }
        return checkFuturesForErrors(false);
    }

    public List<ThreadPoolError> waitAndStop() {
        return waitAndStop(1, TimeUnit.MINUTES);
    }

    public List<ThreadPoolError> waitAndStop(long checkInterval, TimeUnit unit) {
        threadPool.shutdown();
        try {
            while (!threadPool.awaitTermination(checkInterval, unit)) {
                LOG.trace("Waiting for {} tasks to complete", threadPoolQueueSize.get());
            }
        } catch (InterruptedException ex) {
            LOG.error("Thread interrupted", ex);
            Thread.currentThread().interrupt();
        }
        return checkFuturesForErrors(true);
    }

    private List<ThreadPoolError> checkFuturesForErrors(boolean forceLock) {
        try {
            if (forceLock) {
                futuresLock.lock();
            } else {
                if (!futuresLock.tryLock()) {
                    return new ArrayList<>();
                }
            }

            List<ThreadPoolError> ret = new ArrayList<>();
            Iterator<Map.Entry<Future<?>, Callable<?>>> it = futures.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Future<?>, Callable<?>> entry = it.next();
                Future<?> future = entry.getKey();

                if (future.isDone()) {
                    it.remove();
                    try {
                        future.get();
                    } catch (Exception ex) {
                        Throwable cause = ex.getCause();
                        Callable<?> callable = entry.getValue();
                        ret.add(new ThreadPoolError(callable, cause));
                    }
                }
            }
            return ret;
        } finally {
            if (futuresLock.isHeldByCurrentThread()) {
                futuresLock.unlock();
            }
        }
    }

    class CallableWrapper implements Callable<Object> {
        private final Callable<?> callable;

        public CallableWrapper(Callable<?> callable) {
            this.callable = callable;
        }

        @Override
        public Object call() throws Exception {
            int sizeAfterCompletion;
            Object ret;
            try {
                ret = callable.call();
            } catch (Throwable t) {
                checkIfShouldHalt(t);
                throw t;
            } finally {
                sizeAfterCompletion = threadPoolQueueSize.decrementAndGet();
            }

            if (sizeAfterCompletion == 0) {
                try {
                    isEmptyLock.lock();
                    isEmptyCondition.signalAll();
                } finally {
                    isEmptyLock.unlock();
                }
            }
            return ret;
        }

        private void checkIfShouldHalt(Throwable t) {
            boolean shouldHalt = false;
            while (t != null) {
                if (t instanceof ClassNotFoundException) {
                    shouldHalt = true;
                    break;
                } else if (t instanceof FileNotFoundException) {
                    String msg = t.getMessage();
                    if (msg != null && msg.contains(".jar")) {
                        shouldHalt = true;
                        break;
                    }
                }
                t = t.getCause();
            }
            if (shouldHalt) {
                LOG.error("Class or jar file not found so aborting application", t);
                System.exit(1023);
            }
        }
    }
}
