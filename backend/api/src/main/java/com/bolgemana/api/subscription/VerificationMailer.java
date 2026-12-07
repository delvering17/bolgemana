package com.bolgemana.api.subscription;

import com.bolgemana.notification.HtmlMailSender;
import com.bolgemana.notification.SubscriptionLinks;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
class VerificationMailer {

    private final HtmlMailSender mail;
    private final SubscriptionLinks links;

    VerificationMailer(HtmlMailSender mail, SubscriptionLinks links) {
        this.mail = mail;
        this.links = links;
    }

    void send(String email, String token) {
        mail.send(email, "볼게많아 이메일 주소를 인증해 주세요", "subscription-verification-email",
                Map.of("verificationUrl", links.verification(token)));
    }
}
