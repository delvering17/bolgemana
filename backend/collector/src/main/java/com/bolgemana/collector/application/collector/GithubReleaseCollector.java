package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.infrastructure.GithubReleaseClient;
import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;
import com.bolgemana.collector.support.error.CollectException;
import com.bolgemana.collector.support.error.CollectException.Reason;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class GithubReleaseCollector implements UpdateCollector {

    private static final int PAGE_SIZE = 30;
    private static final Pattern NEXT_PAGE = Pattern.compile(";\\s*rel=\"next\"");

    private final GithubReleaseClient githubReleaseClient;
    private final RawUpdateRepository rawUpdates;
    private final CollectionStartDate startDate;

    GithubReleaseCollector(GithubReleaseClient githubReleaseClient, RawUpdateRepository rawUpdates, CollectionStartDate startDate) {
        this.githubReleaseClient = githubReleaseClient;
        this.rawUpdates = rawUpdates;
        this.startDate = startDate;
    }

    @Override
    public UpdateCollectResult execute(Tool tool) {
        try {
            return fetchReleases(tool);
        } catch (RestClientResponseException e) {
            throw new CollectException(Reason.COLLECT_HTTP_FAILED, "GitHub 릴리즈 요청에 실패했습니다.",
                    e.getStatusCode(), e.getResponseBodyAsString(), e);
        } catch (RestClientException e) {
            throw new CollectException(Reason.COLLECT_CONNECTION_FAILED, "GitHub 릴리즈에 연결하지 못했습니다.", null, null, e);
        }
    }

    @Override
    public boolean support(Tool tool) {
        return SourceType.GITHUB_RELEASES.equals(tool.getSourceType());
    }

    private UpdateCollectResult fetchReleases(Tool tool) {
        ResponseEntity<List<GithubReleaseResponse>> response = getPage(tool, 1, startDate.etagWithoutStartDate(tool.getEtag()));
        if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_MODIFIED)) {
            return UpdateCollectResult.notModified();
        }

        boolean initialCollection = !rawUpdates.existsByToolId(tool.getId());
        String etag = startDate.etagWithoutStartDate(response.getHeaders().getETag());
        List<CollectedUpdate> collected = new ArrayList<>();
        int page = 1;
        while (true) {
            List<CollectedUpdate> releases = officialReleases(response.getBody());
            releases.stream().filter(release -> startDate.includes(release.publishedAt())).forEach(collected::add);
            if (!hasNextPage(response.getHeaders()) || reachedCollectionBoundary(tool.getId(), releases, initialCollection)) {
                return UpdateCollectResult.modified(etag, collected);
            }
            page++;
            response = getPage(tool, page, null);
        }
    }

    private ResponseEntity<List<GithubReleaseResponse>> getPage(Tool tool, int page, String etag) {
        URI uri = UriComponentsBuilder.fromUriString(tool.getSourceUrl())
                .replaceQueryParam("per_page", PAGE_SIZE)
                .replaceQueryParam("page", page)
                .build(true)
                .toUri();
        return githubReleaseClient.getReleases(uri, etag);
    }

    private boolean reachedCollectionBoundary(Long toolId, List<CollectedUpdate> officialReleasesOnPage, boolean initialCollection) {
        if (officialReleasesOnPage.isEmpty()) {
            return false;
        }
        return initialCollection || !rawUpdates.findAllExistingIds(toolId,
                officialReleasesOnPage.stream().map(CollectedUpdate::externalId).toList()).isEmpty();
    }

    private static List<CollectedUpdate> officialReleases(List<GithubReleaseResponse> releases) {
        if (releases == null) {
            return List.of();
        }
        return releases.stream()
                .filter(GithubReleaseResponse::isOfficial)
                .map(GithubReleaseResponse::toCollectedUpdate)
                .toList();
    }

    private static boolean hasNextPage(HttpHeaders headers) {
        return headers.getValuesAsList(HttpHeaders.LINK).stream().anyMatch(link -> NEXT_PAGE.matcher(link).find());
    }
}
