package com.bolgemana.collector.support.error;

import com.bolgemana.collector.support.error.base.ExternalApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

public class CollectException extends ExternalApiException {
    public CollectException(String message, HttpStatusCode errorHttpStatus, String errorBody, Throwable e) {
        super(
                "COLLECT_API_EXCEPTION",
                message,
                errorHttpStatus,
                errorBody,
                e
        );
    }
}
