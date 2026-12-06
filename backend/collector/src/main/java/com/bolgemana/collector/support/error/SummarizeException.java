package com.bolgemana.collector.support.error;

import com.bolgemana.collector.support.error.base.DomainException;

public class SummarizeException extends DomainException {

    public SummarizeException(String message) {
        super("SUMMARIZE_EXCEPTION", message);
    }

    public SummarizeException(String message, Throwable cause) {
        super("SUMMARIZE_EXCEPTION", message, cause);
    }
}
