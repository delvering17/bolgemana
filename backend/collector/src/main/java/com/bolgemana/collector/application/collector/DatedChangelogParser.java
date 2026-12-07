package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.CollectedUpdate;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

final class DatedChangelogParser {

    private static final Pattern MARKDOWN_HEADING = Pattern.compile("^#{2,4}\\s+(.+?)(?:\\s+\\{%\\s+id=\"([^\"]+)\"\\s+%})?\\s*$");
    private static final DateTimeFormatter GEMINI_ANCHOR = DateTimeFormatter.ofPattern("MM-dd-uuuu");
    private static final DateTimeFormatter CLAUDE_ANCHOR = DateTimeFormatter.ofPattern("MMMM-d-uuuu", Locale.ENGLISH);

    private DatedChangelogParser() {
    }

    static List<CollectedUpdate> parse(String payload, URI page, String toolName, boolean html, boolean gemini) {
        Function<LocalDate, String> fallbackAnchor = date -> gemini
                ? GEMINI_ANCHOR.format(date) : CLAUDE_ANCHOR.format(date).toLowerCase(Locale.ROOT);
        List<Section> sections = html ? readHtml(payload) : readMarkdown(payload);
        Map<LocalDate, CollectedUpdate> entries = new LinkedHashMap<>();
        for (Section section : sections) {
            String body = section.body().toString().strip();
            if (!body.isBlank()) {
                String anchor = section.anchor().isBlank() ? fallbackAnchor.apply(section.date()) : section.anchor();
                String source = UriComponentsBuilder.fromUri(page).fragment(anchor).build(true).toUriString();
                entries.putIfAbsent(section.date(), new CollectedUpdate(section.date().toString(),
                        toolName + " · " + section.date(), null, body, source, section.date().atStartOfDay()));
            }
        }
        return List.copyOf(entries.values());
    }

    private static List<Section> readMarkdown(String markdown) {
        var sections = new ArrayList<Section>();
        Section current = null;

        for (String line : markdown.lines().toList()) {
            var heading = MARKDOWN_HEADING.matcher(line);
            if (heading.matches()) {
                var date = ChangelogDate.parse(heading.group(1));
                if (date.isPresent()) {
                    current = new Section(date.orElseThrow(), heading.group(2) == null ? "" : heading.group(2));
                    sections.add(current);
                    continue;
                }
            }
            if (current != null) {
                current.body().append(line).append('\n');
            }
        }
        return sections;
    }

    private static List<Section> readHtml(String html) {
        var sections = new ArrayList<Section>();
        var doc = Jsoup.parse(html);
        for (Element heading : doc.select("h2, h3, h4")) {
            var date = ChangelogDate.parse(heading.text());
            if (date.isEmpty() || heading.closest("nav, aside, header, footer") != null) {
                continue;
            }
            var section = new Section(date.orElseThrow(), heading.id());
            for (Element sibling = heading.nextElementSibling(); sibling != null; sibling = sibling.nextElementSibling()) {
                if (sibling.is("h2, h3, h4") && ChangelogDate.parse(sibling.text()).isPresent()) {
                    break;
                }
                section.body().append(sibling.wholeText().strip()).append('\n');
            }
            sections.add(section);
        }
        return sections;
    }

    private record Section(LocalDate date, String anchor, StringBuilder body) {
        Section(LocalDate date, String anchor) {
            this(date, anchor, new StringBuilder());
        }
    }
}
