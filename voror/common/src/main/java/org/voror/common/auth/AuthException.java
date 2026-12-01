package org.voror.common.auth;

public class AuthException extends Exception {

    public enum ErrorCode {
        INVALID_CREDENTIALS(401),
        CASDOOR_UNREACHABLE(503),
        TOKEN_EXPIRED(403),
        CONFIGURATION_ERROR(400),
        UNKNOWN(500);

        private final int httpStatus;
        ErrorCode(int httpStatus) { this.httpStatus = httpStatus; }
        public int httpStatus() { return httpStatus; }
    }

    private final ErrorCode errorCode;

    public AuthException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public AuthException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() { return errorCode; }
}
