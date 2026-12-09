package com.bolgemana.collector.application.collector;

import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

final class ChangelogLinks {

    private ChangelogLinks() {
    }

    static String sectionUrl(URI page, String anchor) {
        return UriComponentsBuilder.fromUri(page).fragment(anchor).build(true).toUriString();
    }
}
