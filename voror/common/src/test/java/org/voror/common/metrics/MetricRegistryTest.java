package org.voror.common.metrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MetricRegistryTest {

    @Test
    void testIncrement() {
        CollectdMetrics writer = new CollectdMetrics("localhost", 25826);
        MetricRegistry registry = new MetricRegistry(writer, "test");

        registry.increment("requests");
        assertEquals(1, registry.getCounter("requests"));

        registry.increment("requests");
        assertEquals(2, registry.getCounter("requests"));

        registry.increment("requests", 5);
        assertEquals(7, registry.getCounter("requests"));

        writer.close();
    }

    @Test
    void testSetGauge() {
        CollectdMetrics writer = new CollectdMetrics("localhost", 25826);
        MetricRegistry registry = new MetricRegistry(writer, "test");

        registry.setGauge("cpu_usage", 45.5);
        registry.setGauge("memory_usage", 72.3);

        writer.close();
    }

    @Test
    void testFlush() {
        CollectdMetrics writer = new CollectdMetrics("localhost", 25826);
        MetricRegistry registry = new MetricRegistry(writer, "test");

        registry.increment("counter1");
        registry.setGauge("gauge1", 1.0);
        registry.flush();

        assertEquals(0, registry.getCounter("counter1"));

        writer.close();
    }

    @Test
    void testGetCounterDefault() {
        CollectdMetrics writer = new CollectdMetrics("localhost", 25826);
        MetricRegistry registry = new MetricRegistry(writer, "test");

        assertEquals(0, registry.getCounter("nonexistent"));

        writer.close();
    }
}
