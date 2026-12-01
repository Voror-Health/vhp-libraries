package org.voror.common.audit.model;

/** Outcome of the audited action (new_plan.md §3.8 {@code result}). */
public enum EventResult {
    SUCCESS,
    DENIED,
    ERROR
}
