package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.ChangelogSection;
import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.infrastructure.ChangelogClient;
import com.bolgemana.collector.support.error.CollectException;
import com.bolgemana.collector.support.error.CollectException.Reason;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Component
class HtmlChangelogCollector implements UpdateCollector {

    private static final Set<String> SOURCES = Set.of("antigravity", "gemini-api", "claude-platform");

    private final ChangelogClient client;
    private final LocalDate since;

    HtmlChangelogCollector(ChangelogClient client, @Value("${bolgemana.collector.changelog-since:}") String since) {
        this.client = client;
        this.since = since.isBlank() ? null : LocalDate.parse(since);
    }

    @Override
    public boolean support(Tool tool) {
        return tool.getSourceType() == SourceType.HTML_CHANGELOG && SOURCES.contains(tool.getSlug());
    }

    @Override
    public UpdateCollectResult execute(Tool tool) {
        URI uri = URI.create(tool.getSourceUrl());
        try {
            // 시작일을 다시 설정한 경우에도 전체 원문을 읽을 수 있도록 조건부 요청을 생략한다.
            String etag = since == null ? tool.getEtag() : null;
            ResponseEntity<String> response = client.get(uri, etag);
            if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_MODIFIED)) {
                return UpdateCollectResult.notModified();
            }

            String payload = response.getBody();
            String newEtag = since == null ? response.getHeaders().getETag() : null;
            return parse(tool, uri, payload, response.getHeaders().getContentType(), response.getStatusCode(), newEtag);
        } catch (RestClientResponseException e) {
            throw new CollectException(Reason.COLLECT_HTTP_FAILED, "공식 변경 이력 요청에 실패했습니다.", e.getStatusCode(), null, e);
        } catch (RestClientException e) {
            throw new CollectException(Reason.COLLECT_CONNECTION_FAILED, "공식 변경 이력에 연결하지 못했습니다.", null, null, e);
        }
    }

    private UpdateCollectResult parse(Tool tool, URI uri, String payload, MediaType type, HttpStatusCode status, String newEtag) {
        if (payload == null) {
            throw emptyChangelog(status);
        }
        if (tool.getSlug().equals("antigravity")) {
            List<CollectedUpdate> updates = AntigravityChangelogParser.parse(payload, uri);
            if (updates.isEmpty()) {
                throw emptyChangelog(status);
            }
            return UpdateCollectResult.modified(newEtag, updates.stream()
                    .filter(update -> includes(update.publishedAt().toLocalDate())).toList());
        }

        List<ChangelogSection> sections = DatedChangelogParser.parse(tool, uri, payload, type);
        if (sections.isEmpty()) {
            throw emptyChangelog(status);
        }
        return UpdateCollectResult.datedChangelog(newEtag, sections.stream().filter(section -> includes(section.date())).toList());
    }

    private boolean includes(LocalDate date) {
        return since == null || !date.isBefore(since);
    }

    private static CollectException emptyChangelog(HttpStatusCode status) {
        return new CollectException(Reason.COLLECT_CHANGELOG_EMPTY, "공식 변경 이력에서 항목을 찾지 못했습니다.", status, null, null);
    }
}
