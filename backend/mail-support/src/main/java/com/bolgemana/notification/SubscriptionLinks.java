package com.bolgemana.notification;

import org.springframework.web.util.UriComponentsBuilder;

public class SubscriptionLinks {

    private final SubscriptionMailProperties properties;

    SubscriptionLinks(SubscriptionMailProperties properties) {
        this.properties = properties;
    }

    public String verification(String token) {
        return link("verify", token);
    }

    public String manage(String token) {
        return link("manage", token);
    }

    public String unsubscribe(String token) {
        return link("unsubscribe", token);
    }

    private String link(String page, String token) {
        UriComponentsBuilder builder = properties.hasFrontend()
                ? UriComponentsBuilder.fromUri(properties.frontendBaseUrl()).pathSegment(page)
                : UriComponentsBuilder.fromUri(properties.apiBaseUrl()).pathSegment("api", "subscriptions", page);
        return builder.queryParam("token", token).build(true).toUriString();
    }
}
