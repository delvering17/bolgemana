package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.collector.application.collector.dto.UpdateCollectResult;
import com.bolgemana.collector.support.util.HashUtils;
import com.bolgemana.domain.RawUpdate;
import com.bolgemana.domain.RawUpdateRepository;
import com.bolgemana.domain.SourceType;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.time.KoreanTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
class ToolUpdateWriter {

    private final ToolRepository tools;
    private final RawUpdateRepository updates;

    ToolUpdateWriter(ToolRepository tools, RawUpdateRepository updates) {
        this.tools = tools;
        this.updates = updates;
    }

    @Transactional
    public void save(Long toolId, String expectedEtag, UpdateCollectResult collected) {
        Tool tool = tools.findByIdForUpdate(toolId)
                .filter(current -> current.isActive() && Objects.equals(current.getEtag(), expectedEtag))
                .orElse(null);
        if (tool == null) {
            return;
        }

        if (!collected.updates().isEmpty()) {
            if (tool.getSourceType() == SourceType.HTML_CHANGELOG
                    && collected.updates().stream().allMatch(ToolUpdateWriter::isDatedChangelog)) {
                saveDatedChanges(toolId, collected.updates());
            } else {
                saveNewUpdates(toolId, collected.updates());
            }
        }
        tool.updateEtag(collected.newEtag());
    }

    private static boolean isDatedChangelog(CollectedUpdate update) {
        return update.publishedAt() != null && update.externalId().equals(update.publishedAt().toLocalDate().toString());
    }

    private void saveDatedChanges(Long toolId, List<CollectedUpdate> changelogs) {
        List<String> dates = changelogs.stream().map(CollectedUpdate::externalId).toList();
        Map<String, List<RawUpdate>> historyByDate = updates.findDatedChangelogHistory(toolId, dates).stream()
                .collect(Collectors.groupingBy(update -> update.getExternalId().split(":", 2)[0]));
        LocalDateTime collectedAt = KoreanTime.now();
        List<RawUpdate> newUpdates = new ArrayList<>();
        for (CollectedUpdate changelog : changelogs) {
            List<RawUpdate> history = historyByDate.get(changelog.externalId());
            if (history == null) {
                newUpdates.add(changelog.toRawUpdate(toolId, collectedAt));
                continue;
            }

            String additions = newChangelogLines(changelog.body(), history);
            if (!additions.isEmpty()) {
                String id = changelog.externalId() + ":" + HashUtils.sha256(changelog.title(), changelog.body());
                CollectedUpdate change = new CollectedUpdate(id, changelog.title(), changelog.releaseVersion(),
                        additions, changelog.sourceUrl(), changelog.publishedAt());
                newUpdates.add(change.toRawUpdate(toolId, collectedAt));
            }
        }
        updates.saveAll(newUpdates);
    }

    private static String newChangelogLines(String body, List<RawUpdate> history) {
        // 이미 저장한 날짜별 원문과 이후 추가분을 함께 사용해 기존 이력의 재수집을 막는다.
        Map<String, Integer> knownLines = new HashMap<>();
        for (RawUpdate previous : history) {
            previous.getRawBody().lines().map(String::strip).filter(line -> !line.isEmpty())
                    .forEach(line -> knownLines.merge(line, 1, Integer::sum));
        }

        List<String> additions = new ArrayList<>();
        for (String line : body.lines().toList()) {
            String text = line.strip();
            if (text.isEmpty()) {
                continue;
            }
            Integer known = knownLines.computeIfPresent(text, (key, count) -> count - 1);
            if (known == null || known < 0) {
                additions.add(line);
            }
        }
        return String.join("\n", additions);
    }

    private void saveNewUpdates(Long toolId, List<CollectedUpdate> collectedUpdates) {
        List<String> externalIds = collectedUpdates.stream().map(CollectedUpdate::externalId).distinct().toList();
        Set<String> knownExternalIds = new HashSet<>(updates.findAllExistingIds(toolId, externalIds));
        LocalDateTime collectedAt = KoreanTime.now();
        List<RawUpdate> newUpdates = new ArrayList<>();
        for (CollectedUpdate update : collectedUpdates) {
            if (knownExternalIds.add(update.externalId())) {
                newUpdates.add(update.toRawUpdate(toolId, collectedAt));
            }
        }
        updates.saveAll(newUpdates);
    }
}
