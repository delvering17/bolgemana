package com.bolgemana.collector.support.error.base;

public class DomainException extends BaseException {

    public DomainException(String errorCode, String message) {
        super(message, errorCode);
    }

    public DomainException(String errorCode, String message, Throwable e) {
        super(errorCode, message, e);
    }
}
