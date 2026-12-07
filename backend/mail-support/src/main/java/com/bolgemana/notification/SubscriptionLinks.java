package com.bolgemana.notification;

import org.springframework.web.util.UriComponentsBuilder;

public class SubscriptionLinks {

    private final SubscriptionUrlProperties properties;

    SubscriptionLinks(SubscriptionUrlProperties properties) {
        this.properties = properties;
    }

    public String verification(String token) {
        return link("verify", "verify", token);
    }

    public String manage(String token) {
        return link("manage", "manage-page", token);
    }

    public String unsubscribe(String token) {
        return link("unsubscribe", "unsubscribe", token);
    }

    private String link(String frontendPage, String apiPage, String token) {
        UriComponentsBuilder builder = properties.hasFrontend()
                ? UriComponentsBuilder.fromUri(properties.frontendBaseUrl()).pathSegment(frontendPage)
                : UriComponentsBuilder.fromUri(properties.apiBaseUrl()).pathSegment("api", "subscriptions", apiPage);
        return builder.queryParam("token", token).build(true).toUriString();
    }
}
