package org.voror.common.web;

import jakarta.ws.rs.core.Response;

public abstract class MappedException extends RuntimeException {

    public MappedException(String message) {
        super(message);
    }

    public MappedException(String message, Throwable cause) {
        super(message, cause);
    }

    public abstract Response.Status getStatus();
}
