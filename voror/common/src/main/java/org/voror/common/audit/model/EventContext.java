package org.voror.common.audit.model;

/**
 * Where/how the action happened: the emitting {@code service}, the distributed
 * {@code traceId} (OpenTelemetry) and originating {@code ip}.
 */
public record EventContext(String service, String traceId, String ip) {
}
