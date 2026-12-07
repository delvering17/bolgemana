package com.bolgemana.api.subscription;

import com.bolgemana.support.error.BaseException;
import org.springframework.http.HttpStatus;

class SubscriptionException extends BaseException {

    private final SubscriptionError error;

    SubscriptionException(SubscriptionError error) {
        this(error, null);
    }

    SubscriptionException(SubscriptionError error, Throwable cause) {
        super(error.name(), error.message(), cause);
        this.error = error;
    }

    HttpStatus status() {
        return error.status();
    }
}
