package org.voror.common.util;

public class ExpiringObject<T> {

    private final long msDuration;
    private T cached;
    private long cachedExpiry;

    public ExpiringObject(long msDuration) {
        this.msDuration = msDuration;
    }

    public static <T> ExpiringObject<T> factoryOneMinute() {
        return new ExpiringObject<>(60_000L);
    }

    public static <T> ExpiringObject<T> factoryFiveMinutes() {
        return new ExpiringObject<>(5 * 60_000L);
    }

    public T get() {
        if (cached == null || isExpired()) {
            return null;
        }
        return this.cached;
    }

    public void set(T obj) {
        this.cachedExpiry = System.currentTimeMillis() + msDuration;
        this.cached = obj;
    }

    private boolean isExpired() {
        return System.currentTimeMillis() > cachedExpiry;
    }
}
