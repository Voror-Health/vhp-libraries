package org.voror.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExpiringCacheTest {

    @Test
    void testPutAndGet() {
        ExpiringCache<String, String> cache = new ExpiringCache<>(60_000);
        cache.put("key1", "value1");
        assertEquals("value1", cache.get("key1"));
    }

    @Test
    void testExpiry() throws InterruptedException {
        ExpiringCache<String, String> cache = new ExpiringCache<>(100);
        cache.put("key1", "value1");
        assertEquals("value1", cache.get("key1"));

        Thread.sleep(150);
        assertNull(cache.get("key1"));
    }

    @Test
    void testRemove() {
        ExpiringCache<String, String> cache = new ExpiringCache<>(60_000);
        cache.put("key1", "value1");
        assertEquals("value1", cache.remove("key1"));
        assertNull(cache.get("key1"));
    }

    @Test
    void testClear() {
        ExpiringCache<String, String> cache = new ExpiringCache<>(60_000);
        cache.put("key1", "value1");
        cache.put("key2", "value2");
        cache.clear();
        assertNull(cache.get("key1"));
        assertNull(cache.get("key2"));
    }

    @Test
    void testDurationEnum() {
        ExpiringCache<String, String> cache = new ExpiringCache<>(ExpiringCache.Duration.OneHour);
        cache.put("key1", "value1");
        assertEquals("value1", cache.get("key1"));
    }
}
