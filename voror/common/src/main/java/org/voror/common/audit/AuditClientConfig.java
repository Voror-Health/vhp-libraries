package org.voror.common.audit;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Configuration for {@link AsyncAuditClient}. Sensible defaults are tuned for the
 * "millions/day, never block the caller" profile in new_plan.md §3.3.
 *
 * @param endpoint         base URL of the Audit API, e.g. {@code https://audit.internal/vhp-audit}
 * @param serviceName      logical name of the emitting service (stamped into context.service)
 * @param tokenSupplier    supplies a current Casdoor M2M bearer token; called per batch,
 *                         so implementations should cache/refresh internally
 *                         (see {@code org.voror.common.auth.CasdoorClient})
 * @param batchSize        max events per HTTP POST to {@code /api/v1/audit/events}
 * @param flushInterval    max time an event waits in the buffer before a partial batch is sent
 * @param bufferCapacity   in-memory ring capacity before events spill to the durable buffer
 * @param durableBufferDir on-disk write-ahead buffer directory (survives Audit API outages);
 *                         {@code null} disables disk spill (in-memory only)
 */
public record AuditClientConfig(
        String endpoint,
        String serviceName,
        Supplier<String> tokenSupplier,
        int batchSize,
        Duration flushInterval,
        int bufferCapacity,
        String durableBufferDir
) {
    public AuditClientConfig {
        if (endpoint == null || endpoint.isBlank())
            throw new IllegalArgumentException("audit endpoint is required");
        if (serviceName == null || serviceName.isBlank())
            throw new IllegalArgumentException("serviceName is required");
        if (batchSize <= 0) batchSize = 500;
        if (flushInterval == null) flushInterval = Duration.ofSeconds(2);
        if (bufferCapacity <= 0) bufferCapacity = 100_000;
    }

    /** Defaults for a service with the given endpoint/name and token source. */
    public static AuditClientConfig defaults(String endpoint, String serviceName,
                                             Supplier<String> tokenSupplier) {
        return new AuditClientConfig(endpoint, serviceName, tokenSupplier,
                500, Duration.ofSeconds(2), 100_000, null);
    }
}
