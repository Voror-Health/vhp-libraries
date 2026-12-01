package org.voror.common.util;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ExpiringCache<K, V> implements Map<K, V> {

    private final Map<K, ExpiringCacheElement<V>> innerMap = new ConcurrentHashMap<>();
    private final long msDuration;

    public enum Duration {
        OneMinute(60_000),
        FiveMinutes(5 * 60_000),
        TenMinutes(10 * 60_000),
        OneHour(60 * 60_000);

        private final long ms;

        Duration(long ms) {
            this.ms = ms;
        }

        public long getMs() {
            return this.ms;
        }
    }

    public ExpiringCache(long msDuration) {
        this.msDuration = msDuration;
    }

    public ExpiringCache(Duration d) {
        this.msDuration = d.getMs();
    }

    @Override
    public int size() {
        throw new UnsupportedOperationException("Not supported in ExpiringCache");
    }

    @Override
    public boolean isEmpty() {
        throw new UnsupportedOperationException("Not supported in ExpiringCache");
    }

    @Override
    public boolean containsKey(Object key) {
        throw new UnsupportedOperationException("Not supported in ExpiringCache");
    }

    @Override
    public boolean containsValue(Object value) {
        throw new UnsupportedOperationException("Not supported in ExpiringCache");
    }

    @Override
    public V get(Object key) {
        ExpiringCacheElement<V> element = innerMap.get(key);
        if (element == null || element.isExpired()) {
            return null;
        }
        return element.getObject();
    }

    @Override
    public V put(K key, V value) {
        ExpiringCacheElement<V> existing = innerMap.put(key, new ExpiringCacheElement<>(value, msDuration));
        if (existing == null || existing.isExpired()) {
            return null;
        }
        return existing.getObject();
    }

    @Override
    public V remove(Object key) {
        ExpiringCacheElement<V> existing = innerMap.remove(key);
        if (existing == null || existing.isExpired()) {
            return null;
        }
        return existing.getObject();
    }

    @Override
    public void putAll(Map<? extends K, ? extends V> m) {
        throw new UnsupportedOperationException("Not supported in ExpiringCache");
    }

    @Override
    public void clear() {
        innerMap.clear();
    }

    @Override
    public Set<K> keySet() {
        throw new UnsupportedOperationException("Not supported in ExpiringCache");
    }

    @Override
    public Collection<V> values() {
        throw new UnsupportedOperationException("Not supported in ExpiringCache");
    }

    @Override
    public Set<Entry<K, V>> entrySet() {
        throw new UnsupportedOperationException("Not supported in ExpiringCache");
    }
}

class ExpiringCacheElement<T> {
    private final T object;
    private final long expiry;

    public ExpiringCacheElement(T object, long msLife) {
        this.object = object;
        this.expiry = System.currentTimeMillis() + msLife;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() > expiry;
    }

    public T getObject() {
        return object;
    }

    public long getExpiry() {
        return expiry;
    }
}
