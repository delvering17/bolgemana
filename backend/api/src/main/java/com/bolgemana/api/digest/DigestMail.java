package com.bolgemana.api.digest;

import com.bolgemana.api.subscription.SubscriptionLinks;
import com.bolgemana.api.subscription.SubscriptionMail;
import com.bolgemana.domain.UpdateSummary;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
class DigestMail {

    private final SubscriptionMail mail;
    private final SubscriptionLinks links;

    DigestMail(SubscriptionMail mail, SubscriptionLinks links) {
        this.mail = mail;
        this.links = links;
    }

    void send(LocalDate date, String email, String manageToken, List<Section> sections) {
        mail.send(email, "볼게많아 · " + date + " 업데이트", "daily-digest", Map.of(
                "date", date,
                "sections", sections,
                "manageUrl", links.manage(manageToken),
                "unsubscribeUrl", links.unsubscribe(manageToken)));
    }

    record Section(String toolName, List<Entry> entries) {
    }

    record Entry(String title, List<String> bullets, String sourceUrl) {

        static Entry from(UpdateSummary summary) {
            var bullets = summary.getContent().lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty())
                    .map(line -> line.startsWith("- ") ? line.substring(2) : line)
                    .toList();
            return new Entry(summary.getTitle(), bullets, webLink(summary.getSourceUrl()));
        }

        private static String webLink(String value) {
            try {
                var uri = URI.create(value);
                return uri.getHost() != null && ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                        ? value : null;
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
