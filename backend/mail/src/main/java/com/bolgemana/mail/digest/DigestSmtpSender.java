package com.bolgemana.mail.digest;

import com.bolgemana.mail.digest.DigestDeliveries.DigestEmail;
import com.bolgemana.mail.digest.DigestDeliveryException.Stage;
import org.eclipse.angus.mail.util.MailConnectException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessagePreparator;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
class DigestSmtpSender {

    private final DigestMail digestMail;
    private final JavaMailSender smtp;

    DigestSmtpSender(DigestMail digestMail, JavaMailSender smtp) {
        this.digestMail = digestMail;
        this.smtp = smtp;
    }

    void submit(DigestEmail email, LocalDate date) {
        Long deliveryId = email.deliveryId();
        MimeMessagePreparator message;
        try {
            message = digestMail.prepare(date, email);
        } catch (RuntimeException e) {
            throw new DigestDeliveryException(deliveryId, Stage.MESSAGE_PREPARATION, e);
        }

        try {
            smtp.send(message);
        } catch (RuntimeException e) {
            throw new DigestDeliveryException(deliveryId, submissionFailureStage(e), e);
        }
    }

    private static Stage submissionFailureStage(RuntimeException failure) {
        return switch (failure) {
            case MailParseException _, MailPreparationException _ -> Stage.MESSAGE_PREPARATION;
            case MailAuthenticationException _ -> Stage.SMTP_AUTHENTICATION;
            case MailSendException sendFailure when sendFailure.getCause() instanceof MailConnectException ->
                    Stage.SMTP_CONNECTION;
            // SMTP는 메시지를 수락한 뒤에도 연결 종료 과정에서 예외를 반환할 수 있다.
            default -> Stage.SMTP_CONFIRMATION;
        };
    }
}
