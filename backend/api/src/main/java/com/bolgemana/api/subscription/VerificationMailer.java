package com.bolgemana.api.subscription;

import org.springframework.stereotype.Component;
import java.util.Map;

@Component
class VerificationMailer {

    private final SubscriptionMail mail;
    private final SubscriptionLinks links;

    VerificationMailer(SubscriptionMail mail, SubscriptionLinks links) {
        this.mail = mail;
        this.links = links;
    }

    void send(String email, String token) {
        mail.send(email, "볼게많아 이메일 주소를 인증해 주세요", "subscription-verification-email",
                Map.of("verificationUrl", links.verification(token)));
    }
}
