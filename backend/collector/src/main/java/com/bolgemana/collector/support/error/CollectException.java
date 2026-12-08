package com.bolgemana.collector.support.error;

import com.bolgemana.collector.support.error.base.ExternalApiException;
import org.springframework.http.HttpStatusCode;

public class CollectException extends ExternalApiException {
    public enum Reason {
        COLLECT_HTTP_FAILED,
        COLLECT_CONNECTION_FAILED,
        COLLECT_CHANGELOG_EMPTY
    }

    public CollectException(Reason reason, String message, HttpStatusCode errorHttpStatus, String errorBody, Throwable cause) {
        super(reason.name(), message, errorHttpStatus, errorBody, cause);
    }
}
