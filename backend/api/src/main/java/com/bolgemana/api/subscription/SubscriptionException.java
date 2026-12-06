package com.bolgemana.api.subscription;

import org.springframework.http.HttpStatus;

class SubscriptionException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    SubscriptionException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    SubscriptionException(HttpStatus status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    HttpStatus status() {
        return status;
    }

    String code() {
        return code;
    }
}
