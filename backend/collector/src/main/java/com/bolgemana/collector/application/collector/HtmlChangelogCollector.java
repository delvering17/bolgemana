package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.infrastructure.ChangelogClient;
import com.bolgemana.collector.support.error.CollectException;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
            var response = client.get(uri, since == null ? tool.getEtag() : null);
            if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_MODIFIED)) {
                return UpdateCollectResult.notModified();
            }

            var payload = response.getBody();
            var type = response.getHeaders().getContentType();
            var updates = payload == null ? List.<CollectedUpdate>of() : parse(tool, uri, payload, type);
            if (updates.isEmpty()) {
                throw new CollectException("공식 변경 이력에서 항목을 찾지 못했습니다.", response.getStatusCode(), null, null);
            }
            var selected = since == null ? updates : updates.stream()
                    .filter(update -> !update.publishedAt().toLocalDate().isBefore(since)).toList();
            return UpdateCollectResult.of(since == null ? response.getHeaders().getETag() : null, selected);
        } catch (RestClientResponseException e) {
            throw new CollectException("공식 변경 이력 요청에 실패했습니다.", e.getStatusCode(), null, e);
        } catch (RestClientException e) {
            throw new CollectException("공식 변경 이력에 연결하지 못했습니다.", null, null, e);
        }
    }

    private static List<CollectedUpdate> parse(Tool tool, URI uri, String payload, MediaType type) {
        if (tool.getSlug().equals("antigravity")) {
            return AntigravityChangelogParser.parse(payload, uri);
        }
        boolean html = type != null && MediaType.TEXT_HTML.isCompatibleWith(type);
        return DatedChangelogParser.parse(payload, uri, tool.getDisplayName(), html, tool.getSlug().equals("gemini-api"));
    }
}
