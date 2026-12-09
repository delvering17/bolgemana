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

    private final String dateId;
    private final Set<String> usedIds = new HashSet<>();
    private final Map<String, Integer> remainingLineCounts = new HashMap<>();
    private int nextSectionNumber;

    private DatedChangelogChanges(LocalDate date, List<RawUpdate> history) {
        dateId = date.toString();
        for (RawUpdate update : history) {
            usedIds.add(update.getExternalId());
            update.getRawBody().lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty())
                    .forEach(line -> remainingLineCounts.merge(line, 1, Integer::sum));
        }
        nextSectionNumber = Math.max(1, usedIds.size());
    }

    static List<CollectedUpdate> findNewUpdates(List<ChangelogSection> sections, List<RawUpdate> storedUpdates) {
        Map<String, List<RawUpdate>> storedUpdatesByDate = storedUpdates.stream()
                .collect(Collectors.groupingBy(update -> update.getExternalId().split(":", 2)[0]));
        Map<LocalDate, List<ChangelogSection>> sectionsByDate = sections.stream()
                .collect(Collectors.groupingBy(ChangelogSection::date, LinkedHashMap::new, Collectors.toList()));
        List<CollectedUpdate> additions = new ArrayList<>();
        sectionsByDate.forEach((date, dailySections) -> {
            List<RawUpdate> history = storedUpdatesByDate.getOrDefault(date.toString(), List.of());
            DatedChangelogChanges changes = new DatedChangelogChanges(date, history);
            changes.collectNewSections(dailySections, additions);
        });
        return List.copyOf(additions);
    }

    private void collectNewSections(List<ChangelogSection> sections, List<CollectedUpdate> additions) {
        for (ChangelogSection section : sections) {
            String body = extractNewLines(section.body());
            if (!body.isEmpty()) {
                additions.add(section.toCollectedUpdate(allocateExternalId(), body));
            }
        }
    }

    private String allocateExternalId() {
        if (usedIds.isEmpty()) {
            usedIds.add(dateId);
            return dateId;
        }
        while (true) {
            String id = dateId + ":section:" + nextSectionNumber;
            nextSectionNumber++;
            if (usedIds.add(id)) {
                return id;
            }
        }
    }

    private String extractNewLines(String body) {
        List<String> additions = new ArrayList<>();
        for (String line : body.lines().toList()) {
            String text = line.strip();
            if (text.isEmpty()) {
                continue;
            }
            int remaining = remainingLineCounts.getOrDefault(text, 0);
            if (remaining == 0) {
                additions.add(line);
            } else {
                remainingLineCounts.put(text, remaining - 1);
            }
        }
        return String.join("\n", additions);
    }
}
