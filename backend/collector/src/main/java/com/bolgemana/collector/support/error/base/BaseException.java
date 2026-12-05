package com.bolgemana.collector.support.error.base;

public abstract class BaseException extends RuntimeException {

    private final String errorCode;

    public BaseException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public BaseException(String errorCode, String message, Throwable e) {
        this.errorCode = errorCode;
        super(message, e);
    }

    public String getErrorCode() {
        return errorCode;
    }
}
