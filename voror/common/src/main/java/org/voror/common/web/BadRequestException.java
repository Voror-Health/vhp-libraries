package org.voror.common.web;

import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.core.Response;

public class BadRequestException extends ClientErrorException {

    public BadRequestException(String message) {
        super(Response.status(Response.Status.BAD_REQUEST).entity(message).build());
    }

    public BadRequestException(String message, Throwable cause) {
        super(Response.status(Response.Status.BAD_REQUEST).entity(message).build(), cause);
    }
}
