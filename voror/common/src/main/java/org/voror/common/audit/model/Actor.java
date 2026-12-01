package org.voror.common.audit.model;

/**
 * Who performed the action. Normally derived server-side from the Casdoor JWT by
 * the ingest API (so a producer can't spoof another actor); {@code source}
 * records where the identity came from, e.g. {@code "casdoor-jwt"}.
 */
public record Actor(String userId, String org, String source) {
}
