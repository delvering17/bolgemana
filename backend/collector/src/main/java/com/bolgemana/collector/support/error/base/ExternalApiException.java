package com.bolgemana.collector.support.error.base;

import com.bolgemana.support.error.BaseException;
import org.springframework.http.HttpStatusCode;

public abstract class ExternalApiException extends BaseException {

    private final HttpStatusCode errorHttpStatus;
    private final String errorBody;

    public ExternalApiException(String errorCode, String message, HttpStatusCode errorHttpStatus, String errorBody, Throwable e) {
        super(errorCode, message, e);
        this.errorHttpStatus = errorHttpStatus;
        this.errorBody = errorBody;
    }

    public HttpStatusCode getErrorHttpStatus() {
        return errorHttpStatus;
    }

    public String getErrorBody() {
        return errorBody;
    }

}
