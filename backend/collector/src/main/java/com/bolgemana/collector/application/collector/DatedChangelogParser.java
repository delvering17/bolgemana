package com.bolgemana.collector.application.collector;

import com.bolgemana.collector.application.collector.dto.ChangelogSection;
import com.bolgemana.domain.Tool;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DatedChangelogParser {

    private static final Pattern MARKDOWN_HEADING = Pattern.compile("^#{2,4}\\s+(.+?)(?:\\s+\\{%\\s+id=\"([^\"]+)\"\\s+%})?\\s*$");
    private static final DateTimeFormatter GEMINI_ANCHOR = DateTimeFormatter.ofPattern("MM-dd-uuuu");
    private static final DateTimeFormatter CLAUDE_ANCHOR = DateTimeFormatter.ofPattern("MMMM-d-uuuu", Locale.ENGLISH);

    private DatedChangelogParser() {
    }

    static List<ChangelogSection> parse(Tool tool, URI page, String payload, MediaType contentType) {
        boolean html = contentType != null && MediaType.TEXT_HTML.isCompatibleWith(contentType);
        List<DatedSection> sections = html ? readHtml(payload) : readMarkdown(payload);
        List<ChangelogSection> changelog = new ArrayList<>();
        for (DatedSection section : sections) {
            String body = section.body().toString().strip();
            if (body.isEmpty()) {
                continue;
            }
            LocalDate date = section.date();
            String anchor = section.anchor().isBlank() ? fallbackAnchor(tool.getSlug(), date) : section.anchor();
            String source = UriComponentsBuilder.fromUri(page).fragment(anchor).build(true).toUriString();
            changelog.add(new ChangelogSection(date, tool.getDisplayName() + " · " + date, body, source));
        }
        return List.copyOf(changelog);
    }

    private static String fallbackAnchor(String slug, LocalDate date) {
        return slug.equals("gemini-api") ? GEMINI_ANCHOR.format(date) : CLAUDE_ANCHOR.format(date).toLowerCase(Locale.ROOT);
    }

    private static List<DatedSection> readMarkdown(String markdown) {
        List<DatedSection> sections = new ArrayList<>();
        DatedSection current = null;

        for (String line : markdown.lines().toList()) {
            Matcher heading = MARKDOWN_HEADING.matcher(line);
            if (heading.matches()) {
                Optional<LocalDate> date = ChangelogDate.parse(heading.group(1));
                if (date.isPresent()) {
                    current = new DatedSection(date.orElseThrow(), heading.group(2) == null ? "" : heading.group(2));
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

    private static List<DatedSection> readHtml(String html) {
        List<DatedSection> sections = new ArrayList<>();
        Document doc = Jsoup.parse(html);
        for (Element heading : doc.select("h2, h3, h4")) {
            Optional<LocalDate> date = ChangelogDate.parse(heading.text());
            if (date.isEmpty() || heading.closest("nav, aside, header, footer") != null) {
                continue;
            }
            DatedSection section = new DatedSection(date.orElseThrow(), heading.id());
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

    private record DatedSection(LocalDate date, String anchor, StringBuilder body) {
        DatedSection(LocalDate date, String anchor) {
            this(date, anchor, new StringBuilder());
        }
    }
}
