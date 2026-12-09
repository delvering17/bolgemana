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

    static List<CollectedUpdate> findNewUpdates(List<ChangelogSection> sections, List<RawUpdate> storedUpdates) {
        Map<String, List<RawUpdate>> storedUpdatesByDate = storedUpdates.stream()
                .collect(Collectors.groupingBy(update -> update.getExternalId().split(":", 2)[0]));
        Map<LocalDate, List<ChangelogSection>> sectionsByDate = sections.stream()
                .collect(Collectors.groupingBy(ChangelogSection::date, LinkedHashMap::new, Collectors.toList()));
        List<CollectedUpdate> additions = new ArrayList<>();
        sectionsByDate.forEach((date, dailySections) -> {
            String dateId = date.toString();
            List<RawUpdate> storedUpdatesForDate = storedUpdatesByDate.getOrDefault(dateId, List.of());
            additions.addAll(findNewUpdatesForDate(dateId, dailySections, storedUpdatesForDate));
        });
        return List.copyOf(additions);
    }

    private static List<CollectedUpdate> findNewUpdatesForDate(String dateId, List<ChangelogSection> sections, List<RawUpdate> storedUpdates) {
        Map<String, Integer> remainingStoredLineCounts = countStoredLines(storedUpdates);
        Set<String> usedIds = storedUpdates.stream()
                .map(RawUpdate::getExternalId)
                .collect(Collectors.toCollection(HashSet::new));
        List<CollectedUpdate> additions = new ArrayList<>();
        int nextSectionNumber = Math.max(1, usedIds.size());
        for (ChangelogSection section : sections) {
            String body = extractNewLines(section.body(), remainingStoredLineCounts);
            if (body.isEmpty()) {
                continue;
            }
            String id = dateId;
            if (!usedIds.isEmpty()) {
                nextSectionNumber = findUnusedSectionNumber(dateId, nextSectionNumber, usedIds);
                id = createSectionId(dateId, nextSectionNumber);
                nextSectionNumber++;
            }
            usedIds.add(id);
            additions.add(new CollectedUpdate(id, section.title(), null, body, section.sourceUrl(), section.date().atStartOfDay()));
        }
        return additions;
    }

    private static Map<String, Integer> countStoredLines(List<RawUpdate> storedUpdates) {
        Map<String, Integer> lineCounts = new HashMap<>();
        storedUpdates.stream()
                .flatMap(update -> update.getRawBody().lines())
                .map(String::strip)
                .filter(line -> !line.isEmpty())
                .forEach(line -> lineCounts.merge(line, 1, Integer::sum));
        return lineCounts;
    }

    private static int findUnusedSectionNumber(String dateId, int firstCandidate, Set<String> usedIds) {
        int sectionNumber = firstCandidate;
        while (usedIds.contains(createSectionId(dateId, sectionNumber))) {
            sectionNumber++;
        }
        return sectionNumber;
    }

    private static String createSectionId(String dateId, int sectionNumber) {
        return dateId + ":section:" + sectionNumber;
    }

    private static String extractNewLines(String body, Map<String, Integer> remainingStoredLineCounts) {
        List<String> additions = new ArrayList<>();
        for (String line : body.lines().toList()) {
            String text = line.strip();
            if (text.isEmpty()) {
                continue;
            }
            Integer remaining = remainingStoredLineCounts.computeIfPresent(text, (key, count) -> count - 1);
            if (remaining == null || remaining < 0) {
                additions.add(line);
            }
        }
        return String.join("\n", additions);
    }
}
