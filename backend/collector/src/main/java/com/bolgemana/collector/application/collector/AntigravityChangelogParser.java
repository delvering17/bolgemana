package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class AntigravityChangelogParser {

    private AntigravityChangelogParser() {
    }

    static List<CollectedUpdate> parse(String html, URI page) {
        Map<String, CollectedUpdate> entries = new LinkedHashMap<>();
        for (Element row : Jsoup.parse(html, page.toString()).select("article.release-entry[id]")) {
            read(row, page).ifPresent(update -> entries.putIfAbsent(update.externalId(), update));
        }
        return List.copyOf(entries.values());
    }

    private static Optional<CollectedUpdate> read(Element row, URI page) {
        Element date = row.selectFirst("time");
        Element headline = row.selectFirst(".rn-headline");
        if (date == null || headline == null) {
            return Optional.empty();
        }
        Optional<LocalDate> publicationDate = ChangelogDate.parse(date.text());
        if (publicationDate.isEmpty()) {
            return Optional.empty();
        }

        List<String> bodyLines = row.select(".rn-summary, li.rn-item").stream()
                .map(element -> element.normalName().equals("li") ? "- " + element.text() : element.text())
                .filter(text -> !text.isBlank()).toList();
        if (bodyLines.isEmpty()) {
            return Optional.empty();
        }

        String title = titleFor(row, headline.text());
        Element versionLink = row.selectFirst("a.rn-version-tag[href]");
        String version = null;
        String source;
        if (versionLink == null) {
            source = UriComponentsBuilder.fromUri(page).fragment(row.id()).build(true).toUriString();
        } else {
            version = versionLink.text();
            source = versionLink.absUrl("href");
        }
        return Optional.of(new CollectedUpdate(row.id(), title, version, String.join("\n", bodyLines),
                source, publicationDate.orElseThrow().atStartOfDay()));
    }

    private static String titleFor(Element row, String headline) {
        Element panel = row.closest(".rn-panel");
        if (panel == null) {
            return headline;
        }
        Element product = panel.selectFirst(".rn-panel-heading");
        return product == null ? headline : product.text() + " · " + headline;
    }
}
