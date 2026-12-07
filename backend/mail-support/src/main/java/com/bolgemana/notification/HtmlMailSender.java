package com.bolgemana.notification;

import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

public class HtmlMailSender {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;
    private final SubscriptionMailProperties properties;

    HtmlMailSender(JavaMailSender mailSender, SpringTemplateEngine templateEngine, SubscriptionMailProperties properties) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.properties = properties;
    }

    public void send(String email, String subject, String template, Map<String, Object> variables) {
        String html = templateEngine.process(template, new Context(Locale.KOREAN, variables));
        mailSender.send(message -> {
            var helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.sender());
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText(html, true);
        });
    }
}
