package com.bolgemana.collector.support.error.base;

import com.bolgemana.support.error.BaseException;

public class DomainException extends BaseException {

    public DomainException(String errorCode, String message) {
        super(errorCode, message);
    }

    public DomainException(String errorCode, String message, Throwable e) {
        super(errorCode, message, e);
    }
}
