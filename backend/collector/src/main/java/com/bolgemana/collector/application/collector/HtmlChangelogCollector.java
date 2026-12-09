package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.ChangelogSection;
import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.infrastructure.ChangelogClient;
import com.bolgemana.collector.support.error.CollectException;
import com.bolgemana.collector.support.error.CollectException.Reason;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.util.List;
import java.util.Set;

@Component
class HtmlChangelogCollector implements UpdateCollector {

    private static final Set<String> SOURCES = Set.of("antigravity", "gemini-api", "claude-platform");

    private final ChangelogClient client;
    private final CollectionStartDate startDate;

    HtmlChangelogCollector(ChangelogClient client, CollectionStartDate startDate) {
        this.client = client;
        this.startDate = startDate;
    }

    @Override
    public boolean support(Tool tool) {
        return tool.getSourceType() == SourceType.HTML_CHANGELOG && SOURCES.contains(tool.getSlug());
    }

    @Override
    public UpdateCollectResult execute(Tool tool) {
        URI uri = URI.create(tool.getSourceUrl());
        try {
            String etag = startDate.etagWithoutStartDate(tool.getEtag());
            ResponseEntity<String> response = client.get(uri, etag);
            if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_MODIFIED)) {
                return UpdateCollectResult.notModified();
            }

            return parse(tool, uri, response);
        } catch (RestClientResponseException e) {
            throw new CollectException(Reason.COLLECT_HTTP_FAILED, "공식 변경 이력 요청에 실패했습니다.", e.getStatusCode(), null, e);
        } catch (RestClientException e) {
            throw new CollectException(Reason.COLLECT_CONNECTION_FAILED, "공식 변경 이력에 연결하지 못했습니다.", null, null, e);
        }
    }

    private UpdateCollectResult parse(Tool tool, URI uri, ResponseEntity<String> response) {
        String payload = response.getBody();
        String newEtag = startDate.etagWithoutStartDate(response.getHeaders().getETag());
        MediaType type = response.getHeaders().getContentType();
        HttpStatusCode status = response.getStatusCode();
        if (payload == null) {
            throw emptyChangelog(status);
        }
        if (tool.getSlug().equals("antigravity")) {
            List<CollectedUpdate> updates = AntigravityChangelogParser.parse(payload, uri);
            if (updates.isEmpty()) {
                throw emptyChangelog(status);
            }
            return UpdateCollectResult.modified(newEtag, updates.stream()
                    .filter(update -> startDate.includes(update.publishedAt())).toList());
        }

        List<ChangelogSection> sections = DatedChangelogParser.parse(tool, uri, payload, type);
        if (sections.isEmpty()) {
            throw emptyChangelog(status);
        }
        return UpdateCollectResult.datedChangelog(newEtag, sections.stream().filter(section -> startDate.includes(section.date())).toList());
    }

    private static CollectException emptyChangelog(HttpStatusCode status) {
        return new CollectException(Reason.COLLECT_CHANGELOG_EMPTY, "공식 변경 이력에서 항목을 찾지 못했습니다.", status, null, null);
    }
}
