package com.bolgemana.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.javamail.MimeMessagePreparator;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

public class HtmlMailSender {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;
    private final String fromAddress;

    HtmlMailSender(JavaMailSender mailSender, SpringTemplateEngine templateEngine,
                   @Value("${bolgemana.subscription.sender:}") String fromAddress) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.fromAddress = fromAddress;
    }

    public void send(String email, String subject, String template, Map<String, Object> variables) {
        send(prepare(email, subject, template, variables));
    }

    public MimeMessagePreparator prepare(String email, String subject, String template, Map<String, Object> variables) {
        String html = templateEngine.process(template, new Context(Locale.KOREAN, variables));
        return message -> {
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText(html, true);
        };
    }

    public void send(MimeMessagePreparator message) {
        mailSender.send(message);
    }
}
