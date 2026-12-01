package org.voror.common.audit;

import org.voror.common.audit.model.AuditEvent;

/**
 * The single audit write path for every VHP service (new_plan.md §3.3).
 *
 * <p>Services never write audit rows to a shared DB connection; they hand events to
 * this client, which is the <em>only</em> producer of the Audit API. That gives one
 * place to enrich, batch, buffer and deliver, and decouples every service from the
 * audit schema and storage engine.</p>
 *
 * <p>Contract: {@link #submit(AuditEvent)} is <b>fire-and-forget and non-blocking</b> —
 * it must never block or fail the clinical/data path. Delivery is asynchronous,
 * batched, and at-least-once (a disk-backed buffer survives an Audit API outage).</p>
 */
public interface AuditClient extends AutoCloseable {

    /**
     * Enqueue an event for asynchronous delivery. Returns immediately. Never throws
     * for delivery reasons — if buffers are saturated the event is spilled to the
     * durable buffer (or, in the last resort, logged and counted as dropped).
     */
    void submit(AuditEvent event);

    /** Best-effort flush of any buffered events. Used on graceful shutdown. */
    void flush();

    @Override
    void close();
}
