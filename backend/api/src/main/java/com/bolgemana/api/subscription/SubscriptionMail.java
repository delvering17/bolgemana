package com.bolgemana.api.subscription;

import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

@Component
public class SubscriptionMail {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;
    private final SubscriptionProperties properties;

    SubscriptionMail(JavaMailSender mailSender, SpringTemplateEngine templateEngine, SubscriptionProperties properties) {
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
