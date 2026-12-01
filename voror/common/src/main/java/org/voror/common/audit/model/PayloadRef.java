package org.voror.common.audit.model;

/**
 * Plane B pointer — present only when an event carries a body (a full message,
 * a before/after diff, an export). The body itself lives in object storage
 * (S3 WORM); this references it by {@code objectKey}, records its
 * {@code contentHash} for tamper-evidence, and names the per-patient data key
 * ({@code encKeyId}) that enables crypto-shredding for erasure (§3.7).
 */
public record PayloadRef(String objectKey, String contentHash, String encKeyId) {
}
