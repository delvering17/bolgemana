package com.bolgemana.collector.application;

import com.bolgemana.collector.application.collector.dto.ChangelogSection;
import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import com.bolgemana.domain.RawUpdate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class DatedChangelogChanges {

    private DatedChangelogChanges() {
    }

    static List<CollectedUpdate> detect(List<ChangelogSection> sections, List<RawUpdate> history) {
        Map<String, List<RawUpdate>> historyByDate = history.stream()
                .collect(Collectors.groupingBy(update -> update.getExternalId().split(":", 2)[0]));
        Map<LocalDate, List<ChangelogSection>> sectionsByDate = sections.stream()
                .collect(Collectors.groupingBy(ChangelogSection::date, LinkedHashMap::new, Collectors.toList()));
        List<CollectedUpdate> additions = new ArrayList<>();
        sectionsByDate.forEach((date, dailySections) -> {
            String dateId = date.toString();
            additions.addAll(detectForDate(dateId, dailySections, historyByDate.getOrDefault(dateId, List.of())));
        });
        return List.copyOf(additions);
    }

    private static List<CollectedUpdate> detectForDate(String date, List<ChangelogSection> sections, List<RawUpdate> history) {
        // 날짜 단위로 저장된 기존 행도 기준에 포함해 이미 요약한 본문을 다시 저장하지 않는다.
        Map<String, Integer> knownLines = new HashMap<>();
        Set<String> usedIds = new HashSet<>();
        for (RawUpdate previous : history) {
            usedIds.add(previous.getExternalId());
            previous.getRawBody().lines().map(String::strip).filter(line -> !line.isEmpty())
                    .forEach(line -> knownLines.merge(line, 1, Integer::sum));
        }

        List<CollectedUpdate> additions = new ArrayList<>();
        int nextSectionNumber = Math.max(1, usedIds.size());
        for (ChangelogSection section : sections) {
            String body = newLines(section.body(), knownLines);
            if (body.isEmpty()) {
                continue;
            }
            String id = usedIds.isEmpty() ? date : date + ":section:" + nextSectionNumber++;
            while (!usedIds.add(id)) {
                id = date + ":section:" + nextSectionNumber++;
            }
            additions.add(new CollectedUpdate(id, section.title(), null, body, section.sourceUrl(), section.date().atStartOfDay()));
        }
        return additions;
    }

    private static String newLines(String body, Map<String, Integer> knownLines) {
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
}
