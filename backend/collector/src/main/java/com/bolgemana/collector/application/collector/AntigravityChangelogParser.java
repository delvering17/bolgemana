package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

final class AntigravityChangelogParser {

    private AntigravityChangelogParser() {
    }

    static List<CollectedUpdate> parse(String html, URI page) {
        var entries = new LinkedHashMap<String, CollectedUpdate>();
        for (Element row : Jsoup.parse(html, page.toString()).select("article.release-entry[id]")) {
            read(row, page).ifPresent(update -> entries.putIfAbsent(update.externalId(), update));
        }
        return List.copyOf(entries.values());
    }

    private static Optional<CollectedUpdate> read(Element row, URI page) {
        var date = row.selectFirst("time");
        var headline = row.selectFirst(".rn-headline");
        var version = row.selectFirst("a.rn-version-tag[href]");
        if (date == null || headline == null) {
            return Optional.empty();
        }

        var body = row.select(".rn-summary, li.rn-item").stream()
                .map(element -> element.normalName().equals("li") ? "- " + element.text() : element.text())
                .filter(text -> !text.isBlank()).toList();
        if (body.isEmpty()) {
            return Optional.empty();
        }

        var panel = row.closest(".rn-panel");
        var product = panel == null ? null : panel.selectFirst(".rn-panel-heading");
        String title = product == null ? headline.text() : product.text() + " · " + headline.text();
        String source = version == null
                ? UriComponentsBuilder.fromUri(page).fragment(row.id()).build(true).toUriString()
                : version.absUrl("href");
        return ChangelogDate.parse(date.text()).map(published ->
                new CollectedUpdate(row.id(), title, version == null ? null : version.text(),
                        String.join("\n", body), source, published.atStartOfDay()));
    }
}
