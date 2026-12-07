package com.bolgemana.collector.support.error;

public class SummaryInputTooLongException extends SummarizeException {

    public SummaryInputTooLongException(String message) {
        super(message);
    }

    public SummaryInputTooLongException(String message, Throwable cause) {
        super(message, cause);
    }
}
