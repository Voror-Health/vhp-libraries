package org.voror.common.util;

import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ExpiringSet<V> implements Set<V> {

    private final Map<V, ExpiringCacheElement<V>> innerMap = new ConcurrentHashMap<>();
    private final long msDuration;

    public ExpiringSet(long msDuration) {
        this.msDuration = msDuration;
    }

    public ExpiringSet(ExpiringCache.Duration d) {
        this.msDuration = d.getMs();
    }

    public ExpiringSet(long msDuration, int initialCapacity) {
        this.msDuration = msDuration;
    }

    public ExpiringSet(long msDuration, Collection<? extends V> c) {
        this.msDuration = msDuration;
    }

    @Override
    public boolean add(V value) {
        ExpiringCacheElement<V> existing = innerMap.put(value, new ExpiringCacheElement<>(value, msDuration));
        return existing == null || existing.isExpired();
    }

    @Override
    public boolean remove(Object key) {
        ExpiringCacheElement<V> existing = innerMap.remove(key);
        return existing != null && !existing.isExpired();
    }

    @Override
    public boolean contains(Object key) {
        ExpiringCacheElement<V> element = innerMap.get(key);
        return element != null && !element.isExpired();
    }

    @Override
    public int size() {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public boolean isEmpty() {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public Iterator<V> iterator() {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public Object[] toArray() {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public <T> T[] toArray(T[] a) {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public boolean containsAll(Collection<?> c) {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public boolean addAll(Collection<? extends V> c) {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public boolean removeAll(Collection<?> c) {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public void clear() {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }

    @Override
    public boolean retainAll(Collection<?> c) {
        throw new UnsupportedOperationException("Not supported in ExpiringSet");
    }
}
