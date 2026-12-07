package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.infrastructure.GithubReleaseClient;
import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;
import com.bolgemana.collector.support.error.CollectException;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;

@Component
public class GithubReleaseCollector implements UpdateCollector {

    private final GithubReleaseClient githubReleaseClient;
    private final Logger log = LoggerFactory.getLogger(GithubReleaseCollector.class);

    public GithubReleaseCollector(GithubReleaseClient githubReleaseClient) {
        this.githubReleaseClient = githubReleaseClient;
    }

    @Override
    public UpdateCollectResult execute(Tool tool) {
        URI uri = UriComponentsBuilder.fromUriString(tool.getSourceUrl())
                .queryParam("per_page", 30)
                .build(true)
                .toUri();
        try {
            ResponseEntity<List<GithubReleaseResponse>> responseEntity = githubReleaseClient.getReleases(uri, tool.getEtag());

            return toUpdateCollectResult(responseEntity);
        } catch (RestClientResponseException e) {
            log.error("Github API 실패 status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString(), e);
            throw new CollectException("GithubRelease API 호출에 실패했습니다.", e.getStatusCode(), e.getResponseBodyAsString(), e);
        } catch (RestClientException e) {
            log.error("Github API 통신 오류", e);
            throw new CollectException("GithubRelease API 통신에 실패했습니다.", null, null, e);
        }
    }

    @Override
    public boolean support(Tool tool) {
        return SourceType.GITHUB_RELEASES.equals(tool.getSourceType());
    }

    private static @NonNull UpdateCollectResult toUpdateCollectResult(ResponseEntity<List<GithubReleaseResponse>> responseEntity) {
        HttpStatusCode statusCode = responseEntity.getStatusCode();
        if (statusCode.isSameCodeAs(HttpStatus.NOT_MODIFIED)) {
            return UpdateCollectResult.notModified();
        }

        List<GithubReleaseResponse> responseList = responseEntity.getBody();
        String eTag = responseEntity.getHeaders().getETag();

        if (responseList == null || responseList.isEmpty()) {
            return UpdateCollectResult.modified(
                    eTag,
                    List.of());
        }

        return UpdateCollectResult.modified(
                eTag,
                responseList.stream()
                        .filter(GithubReleaseResponse::isOfficial)
                        .map(GithubReleaseResponse::toCollectedUpdate)
                        .toList()
        );
    }

}
