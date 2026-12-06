package com.bolgemana.api.subscription;

import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
class VerificationMailer {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;
    private final SubscriptionProperties properties;

    VerificationMailer(JavaMailSender mailSender, SpringTemplateEngine templateEngine,
                       SubscriptionProperties properties) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.properties = properties;
    }

    void send(String email, String token) {
        var link = properties.hasFrontend()
                ? UriComponentsBuilder.fromUri(properties.frontendBaseUrl()).pathSegment("verify")
                : UriComponentsBuilder.fromUri(properties.apiBaseUrl()).pathSegment("api", "subscriptions", "verify");
        var context = new Context(Locale.KOREAN);
        context.setVariable("verificationUrl", link.queryParam("token", token).build(true).toUriString());
        String html = templateEngine.process("subscription-verification-email", context);

        mailSender.send(message -> {
            var helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.sender());
            helper.setTo(email);
            helper.setSubject("볼게많아 이메일 주소를 인증해 주세요");
            helper.setText(html, true);
        });
    }
}
