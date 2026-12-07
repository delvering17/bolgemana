package com.bolgemana.support.error;

public abstract class BaseException extends RuntimeException {

    private final String errorCode;

    public BaseException(String errorCode, String message) {
        this(errorCode, message, null);
    }

    public BaseException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
