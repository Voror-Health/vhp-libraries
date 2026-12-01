package org.voror.common.util;

import java.util.concurrent.Callable;

public record ThreadPoolError(Callable<?> callable, Throwable exception) {
    public Throwable getException() { return exception; }
}
