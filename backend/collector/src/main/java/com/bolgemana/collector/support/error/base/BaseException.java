package com.bolgemana.collector.support.error.base;

public abstract class BaseException extends RuntimeException {

    private final String errorCode;

    public BaseException(String errorCode, String message) {
        this(errorCode, message, null);
    }

    public BaseException(String errorCode, String message, Throwable e) {
        super(message, e);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
