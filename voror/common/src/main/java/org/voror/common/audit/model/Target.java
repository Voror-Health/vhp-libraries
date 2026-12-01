package org.voror.common.audit.model;

/**
 * What the action was performed on. {@code patientId} is the pseudonymised
 * patient reference; {@code resource} is an optional finer-grained pointer such
 * as {@code "Observation/123"}.
 */
public record Target(String patientId, String resource) {
}
