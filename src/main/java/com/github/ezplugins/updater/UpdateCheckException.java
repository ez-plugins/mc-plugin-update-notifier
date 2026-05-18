package com.github.ezplugins.updater;

public class UpdateCheckException extends Exception {
    private final ErrorType errorType;

    public UpdateCheckException(ErrorType errorType, String message) {
        super(message);
        this.errorType = errorType;
    }

    public UpdateCheckException(ErrorType errorType, String message, Throwable cause) {
        super(message, cause);
        this.errorType = errorType;
    }

    public ErrorType getErrorType() {
        return errorType;
    }

    public enum ErrorType {
        NOT_FOUND,
        UNAUTHORIZED,
        RATE_LIMITED,
        NETWORK_ERROR,
        TIMEOUT,
        INVALID_RESPONSE,
        BAD_REQUEST,
        UNKNOWN_HTTP_ERROR
    }
}
