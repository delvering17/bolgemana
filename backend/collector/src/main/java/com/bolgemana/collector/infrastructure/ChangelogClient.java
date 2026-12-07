package com.bolgemana.collector.infrastructure;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.net.URI;

@HttpExchange(accept = {"text/html", "text/markdown", "text/plain"})
public interface ChangelogClient {

    @GetExchange
    ResponseEntity<String> get(URI uri,
                               @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String etag);
}
