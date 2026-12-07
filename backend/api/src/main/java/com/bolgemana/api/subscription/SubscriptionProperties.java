package com.bolgemana.api.subscription;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties("bolgemana.subscription")
record SubscriptionProperties(Duration verificationTtl, String sender, URI apiBaseUrl, URI frontendBaseUrl) {

    SubscriptionProperties {
        verificationTtl = Objects.requireNonNullElse(verificationTtl, Duration.ofHours(24));
        validateBaseUrl(apiBaseUrl, "PUBLIC_API_BASE_URL");
        validateBaseUrl(frontendBaseUrl, "FRONTEND_BASE_URL");
    }

    boolean hasFrontend() {
        return frontendBaseUrl != null && !frontendBaseUrl.toString().isBlank();
    }

    private static void validateBaseUrl(URI uri, String property) {
        if (uri != null && !uri.toString().isBlank()
                && (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                        || uri.getHost() == null || uri.getUserInfo() != null
                        || uri.getQuery() != null || uri.getFragment() != null)) {
            throw new IllegalArgumentException(property + "에는 쿼리와 프래그먼트가 없는 HTTP(S) 주소를 설정해 주세요.");
        }
    }
}
