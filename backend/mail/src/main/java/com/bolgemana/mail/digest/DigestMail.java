package com.bolgemana.mail.digest;

import com.bolgemana.mail.digest.DigestToolUpdates.DigestUpdate;
import com.bolgemana.notification.HtmlMailSender;
import com.bolgemana.notification.SubscriptionLinks;
import org.springframework.mail.javamail.MimeMessagePreparator;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Component
class DigestMail {

    private final HtmlMailSender mail;
    private final SubscriptionLinks links;

    DigestMail(HtmlMailSender mail, SubscriptionLinks links) {
        this.mail = mail;
        this.links = links;
    }

    MimeMessagePreparator prepare(LocalDate date, String email, String manageToken, List<DigestToolUpdates> updates) {
        List<ToolSection> sections = updates.stream().map(ToolSection::from).toList();
        return mail.prepare(email, "볼게많아 · " + date + " 업데이트", "daily-digest", Map.of(
                "date", date,
                "sections", sections,
                "manageUrl", links.manage(manageToken),
                "unsubscribeUrl", links.unsubscribe(manageToken)));
    }

    void send(MimeMessagePreparator message) {
        mail.send(message);
    }

    record ToolSection(String toolName, List<UpdateEntry> entries) {

        static ToolSection from(DigestToolUpdates toolUpdates) {
            List<UpdateEntry> entries = toolUpdates.updates().stream().map(UpdateEntry::from).toList();
            return new ToolSection(toolUpdates.toolName(), entries);
        }
    }

    record UpdateEntry(String title, List<String> bullets, String sourceUrl) {

        static UpdateEntry from(DigestUpdate update) {
            List<String> bullets = update.content().lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty())
                    .map(line -> line.startsWith("- ") ? line.substring(2) : line)
                    .toList();
            return new UpdateEntry(update.title(), bullets, webLink(update.sourceUrl()));
        }

        private static String webLink(String value) {
            try {
                URI uri = URI.create(value);
                return uri.getHost() != null && ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                        ? value : null;
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
