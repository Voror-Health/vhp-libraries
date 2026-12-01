package org.voror.common.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.audit.model.AuditEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Default {@link AuditClient} — async, batched, fire-and-forget delivery to the Audit API
 * over HTTP (new_plan.md §3.3).
 *
 * <p>Design:</p>
 * <ul>
 *   <li>{@link #submit} does a non-blocking {@code offer} onto an in-memory ring and returns.
 *       It never blocks the clinical path; if the ring is full the event spills to the durable
 *       buffer (TODO) or is counted as dropped — the caller is never impacted.</li>
 *   <li>A single background drainer batches up to {@code batchSize} events (or whatever has
 *       accumulated within {@code flushInterval}) and POSTs them as a JSON array to
 *       {@code /api/v1/audit/events} with a Casdoor bearer token.</li>
 *   <li>Delivery is at-least-once: on failure the batch is retried; the ingest side is
 *       idempotent on {@code AuditEvent.id}.</li>
 * </ul>
 *
 * <p>Uses the JDK {@link HttpClient} so it adds no new dependency to {@code voror-common}.</p>
 */
public class AsyncAuditClient implements AuditClient {

    private static final Logger log = LoggerFactory.getLogger(AsyncAuditClient.class);

    private final AuditClientConfig config;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http;
    private final BlockingQueue<AuditEvent> ring;
    private final Thread drainer;
    private final AtomicLong dropped = new AtomicLong();
    private volatile boolean running = true;

    public AsyncAuditClient(AuditClientConfig config) {
        this.config = config;
        this.ring = new ArrayBlockingQueue<>(config.bufferCapacity());
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.drainer = new Thread(this::drainLoop, "audit-client-drainer");
        this.drainer.setDaemon(true);
        this.drainer.start();
        log.info("AsyncAuditClient started: endpoint={} service={} batchSize={} flush={}ms",
                config.endpoint(), config.serviceName(), config.batchSize(),
                config.flushInterval().toMillis());
    }

    @Override
    public void submit(AuditEvent event) {
        if (event == null) return;
        if (!ring.offer(event)) {
            // TODO(P1): spill to config.durableBufferDir() disk WAL instead of dropping,
            // so an Audit API outage combined with a full ring never loses events.
            long n = dropped.incrementAndGet();
            if (n % 1000 == 1) {
                log.warn("Audit ring full — event dropped (total dropped={}). "
                        + "Enable durable buffer or raise bufferCapacity.", n);
            }
        }
    }

    private void drainLoop() {
        final long flushMs = config.flushInterval().toMillis();
        final List<AuditEvent> batch = new ArrayList<>(config.batchSize());
        while (running || !ring.isEmpty()) {
            try {
                AuditEvent first = ring.poll(flushMs, TimeUnit.MILLISECONDS);
                if (first == null) continue;      // idle tick, nothing to send
                batch.add(first);
                ring.drainTo(batch, config.batchSize() - 1);
                sendWithRetry(batch);
                batch.clear();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("Unexpected error in audit drain loop", e);
                batch.clear();
            }
        }
    }

    private void sendWithRetry(List<AuditEvent> batch) {
        // At-least-once: bounded retry here; the durable buffer (TODO) backs longer outages.
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                byte[] body = mapper.writeValueAsBytes(batch);
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(config.endpoint() + "/api/v1/audit/events"))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + config.tokenSupplier().get())
                        .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                        .build();
                HttpResponse<Void> resp = http.send(req, HttpResponse.BodyHandlers.discarding());
                if (resp.statusCode() / 100 == 2) return;
                log.warn("Audit ingest returned {} (attempt {}/3, {} events)",
                        resp.statusCode(), attempt, batch.size());
            } catch (Exception e) {
                log.warn("Audit ingest POST failed (attempt {}/3): {}", attempt, e.toString());
            }
            sleepBackoff(attempt);
        }
        // TODO(P1): on exhausting retries, persist batch to durable buffer for later drain.
        log.error("Audit batch of {} events undelivered after retries — buffering required",
                batch.size());
    }

    private static void sleepBackoff(int attempt) {
        try {
            Thread.sleep(Math.min(1000L * attempt, 3000L));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void flush() {
        // Drainer runs continuously; give it a brief window to empty the ring.
        long deadline = System.currentTimeMillis() + 5000;
        while (!ring.isEmpty() && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
        }
    }

    @Override
    public void close() {
        running = false;
        flush();
        drainer.interrupt();
        if (dropped.get() > 0) {
            log.warn("AsyncAuditClient closing with {} dropped events over its lifetime", dropped.get());
        }
    }

    /** Lifetime count of events dropped due to a saturated ring (for metrics/tests). */
    public long droppedCount() {
        return dropped.get();
    }
}
