package org.voror.common.metrics;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class MetricRegistry {

    private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
    private final Map<String, Double> gauges = new ConcurrentHashMap<>();
    private final CollectdMetrics writer;
    private final String prefix;

    public MetricRegistry(CollectdMetrics writer, String prefix) {
        this.writer = writer;
        this.prefix = prefix;
    }

    public void increment(String name) {
        counters.computeIfAbsent(name, k -> new AtomicLong(0)).incrementAndGet();
    }

    public void increment(String name, long amount) {
        counters.computeIfAbsent(name, k -> new AtomicLong(0)).addAndGet(amount);
    }

    public void setGauge(String name, double value) {
        gauges.put(name, value);
    }

    public void flush() {
        counters.forEach((name, value) -> {
            writer.send(prefix + "." + name, value.get(), MetricType.COUNTER);
            value.set(0);
        });
        gauges.forEach((name, value) ->
                writer.send(prefix + "." + name, value, MetricType.GAUGE));
    }

    public long getCounter(String name) {
        return counters.getOrDefault(name, new AtomicLong(0)).get();
    }
}
