package org.voror.common.audit.model;

/**
 * Canonical audit event types (new_plan.md §2.12). Every audit record carries
 * exactly one of these. Kept as an enum so producers can't invent ad-hoc types
 * and the query/reporting layer has a fixed, indexable vocabulary.
 */
public enum EventType {
    USER_LOGIN,
    USER_PERMISSION_CHANGE,
    DPA_CHECK,
    DATA_ACCESS,
    DATA_MODIFICATION,
    DATA_EXPORT,
    AGREEMENT_CREATED,
    AGREEMENT_MODIFIED,
    AGREEMENT_DELETED,
    SUBSCRIBER_DELIVERY,
    SUBSCRIBER_DELIVERY_FAIL,
    LOGIN_FAILURE
}
