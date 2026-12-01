package org.voror.common.config;

public class ConfigManagerException extends RuntimeException {
    public ConfigManagerException(String message) {
        super(message);
    }

    public ConfigManagerException(String message, Throwable cause) {
        super(message, cause);
    }
}
