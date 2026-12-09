package com.bolgemana.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

@ConfigurationProperties("bolgemana.subscription")
public record SubscriptionUrlProperties(URI apiBaseUrl, URI frontendBaseUrl) {

    public SubscriptionUrlProperties {
        validateBaseUrl(apiBaseUrl, "PUBLIC_API_BASE_URL");
        validateBaseUrl(frontendBaseUrl, "FRONTEND_BASE_URL");
    }

    public boolean hasFrontend() {
        return isConfigured(frontendBaseUrl);
    }

    private static void validateBaseUrl(URI uri, String property) {
        if (!isConfigured(uri)) {
            return;
        }
        boolean http = "http".equals(uri.getScheme()) || "https".equals(uri.getScheme());
        if (!http || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException(property + "에는 쿼리와 프래그먼트가 없는 HTTP(S) 주소를 설정해 주세요.");
        }
    }

    private static boolean isConfigured(URI uri) {
        return uri != null && !uri.toString().isBlank();
    }
}
