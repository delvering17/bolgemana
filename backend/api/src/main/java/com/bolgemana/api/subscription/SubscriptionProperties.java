package com.bolgemana.api.subscription;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties("bolgemana.subscription")
record SubscriptionProperties(Duration verificationTtl) {

    SubscriptionProperties {
        verificationTtl = Objects.requireNonNullElse(verificationTtl, Duration.ofHours(24));
    }
}
