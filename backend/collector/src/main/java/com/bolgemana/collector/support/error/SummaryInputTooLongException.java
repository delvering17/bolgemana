package com.bolgemana.collector.support.error;

public class SummaryInputTooLongException extends SummarizeException {

    public SummaryInputTooLongException(String message) {
        super(Reason.SUMMARY_INPUT_TOO_LONG, message);
    }

    public SummaryInputTooLongException(String message, Throwable cause) {
        super(Reason.SUMMARY_INPUT_TOO_LONG, message, cause);
    }
}
