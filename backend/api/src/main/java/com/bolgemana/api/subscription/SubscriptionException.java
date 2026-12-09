package com.bolgemana.api.subscription;

import com.bolgemana.support.error.BaseException;

class SubscriptionException extends BaseException {

    private final SubscriptionError error;

    SubscriptionException(SubscriptionError error) {
        this(error, null);
    }

    SubscriptionException(SubscriptionError error, Throwable cause) {
        super(error.name(), error.message(), cause);
        this.error = error;
    }

    SubscriptionError error() {
        return error;
    }
}
