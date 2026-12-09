package com.bolgemana.mail.digest;

import com.bolgemana.mail.digest.DigestDeliveries.DigestEmail;
import com.bolgemana.mail.digest.DigestDeliveryException.Stage;
import jakarta.mail.SendFailedException;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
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
            case MailSendException sendFailure -> mailSendFailureStage(sendFailure);
            default -> Stage.SMTP_CONFIRMATION;
        };
    }

    private static Stage mailSendFailureStage(MailSendException failure) {
        Exception[] messageFailures = failure.getMessageExceptions();
        if (messageFailures.length != 1) {
            return Stage.SMTP_CONFIRMATION;
        }
        Exception messageFailure = messageFailures[0];
        // JavaMailSenderImpl은 연결 실패 원인을 전송하지 못한 메시지에도 기록한다.
        if (messageFailure == failure.getCause()) {
            return Stage.SMTP_CONNECTION;
        }
        if (wasRejected(messageFailure)) {
            return Stage.SMTP_REJECTED;
        }
        return Stage.SMTP_CONFIRMATION;
    }

    private static boolean wasRejected(Exception failure) {
        return switch (failure) {
            case SMTPSendFailedException rejected -> isNegativeReply(rejected.getReturnCode());
            case SMTPAddressFailedException rejected -> isNegativeReply(rejected.getReturnCode());
            case SendFailedException rejected when rejected.getNextException() instanceof SMTPAddressFailedException address ->
                    (rejected.getValidSentAddresses() == null || rejected.getValidSentAddresses().length == 0)
                            && isNegativeReply(address.getReturnCode());
            default -> false;
        };
    }

    private static boolean isNegativeReply(int code) {
        return code >= 400 && code < 600;
    }
}
