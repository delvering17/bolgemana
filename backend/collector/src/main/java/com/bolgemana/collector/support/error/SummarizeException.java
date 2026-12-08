package com.bolgemana.collector.support.error;

import com.bolgemana.collector.support.error.base.DomainException;

public class SummarizeException extends DomainException {

    public enum Reason {
        SUMMARY_INPUT_TOO_LONG,
        SUMMARY_REQUEST_FAILED,
        SUMMARY_RESPONSE_INVALID,
        SUMMARY_OUTPUT_TRUNCATED,
        SUMMARY_SAVE_FAILED
    }

    public SummarizeException(Reason reason, String message) {
        this(reason, message, null);
    }

    public SummarizeException(Reason reason, String message, Throwable cause) {
        super(reason.name(), message, cause);
    }
}
