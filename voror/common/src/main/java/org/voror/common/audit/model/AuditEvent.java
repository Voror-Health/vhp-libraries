package org.voror.common.audit.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * The canonical audit event (new_plan.md §3.8) — the single wire + storage shape
 * shared by the {@link org.voror.common.audit.AuditClient} (producer side) and the
 * Audit API (ingest/query side).
 *
 * <p>Producers populate everything except the tamper-evidence fields. {@code prevHash}
 * and {@code hash} are assigned server-side at ingest, when the event is linked into
 * the chain; they are {@code null} on submission and populated on query responses.</p>
 *
 * <p>{@code occurredAt} is an ISO-8601 UTC instant string (e.g. {@code 2026-07-05T12:00:00Z}).
 * A string is used deliberately so the model has no Jackson time-module dependency; the
 * ingest layer parses it to {@code timestamptz}.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuditEvent(
        UUID id,
        EventType type,
        String occurredAt,
        Actor actor,
        Target target,
        EventContext context,
        EventResult result,
        PayloadRef payloadRef,
        String prevHash,
        String hash
) {
    /**
     * Convenience factory for producers: assigns a fresh id and leaves the
     * hash-chain fields for the server to fill.
     */
    public static AuditEvent of(EventType type, String occurredAt, Actor actor,
                                Target target, EventContext context, EventResult result,
                                PayloadRef payloadRef) {
        return new AuditEvent(UUID.randomUUID(), type, occurredAt, actor, target,
                context, result, payloadRef, null, null);
    }
}
