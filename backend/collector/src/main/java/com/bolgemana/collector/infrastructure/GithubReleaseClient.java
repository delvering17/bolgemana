package com.bolgemana.collector.infrastructure;

import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.net.URI;
import java.util.List;

@HttpExchange(accept = "application/vnd.github+json")
public interface GithubReleaseClient {

    @GetExchange
    ResponseEntity<List<GithubReleaseResponse>> getReleases(
            URI uri,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch
    );

}
