package com.bolgemana.mail.digest;

import com.bolgemana.support.error.BaseException;

final class DigestDeliveryException extends BaseException {

    enum Stage {
        MESSAGE_PREPARATION("DIGEST_MESSAGE_PREPARATION_FAILED"),
        SMTP_AUTHENTICATION("DIGEST_SMTP_AUTHENTICATION_FAILED"),
        SMTP_CONNECTION("DIGEST_SMTP_CONNECTION_FAILED"),
        SMTP_REJECTED("DIGEST_SMTP_REJECTED"),
        SMTP_CONFIRMATION("DIGEST_SMTP_ACCEPTANCE_UNKNOWN"),
        RESULT_WRITE("DIGEST_RESULT_WRITE_FAILED");

        private final String code;

        Stage(String code) {
            this.code = code;
        }
    }

    private final Long deliveryId;
    private final Stage stage;

    DigestDeliveryException(Long deliveryId, Stage stage, RuntimeException cause) {
        super(stage.code, "뉴스레터 발송 처리", cause);
        this.deliveryId = deliveryId;
        this.stage = stage;
    }

    Long deliveryId() {
        return deliveryId;
    }

    boolean acceptanceUnknown() {
        return stage == Stage.SMTP_CONFIRMATION;
    }

    String diagnostic() {
        return getErrorCode() + " (" + getCause().getClass().getSimpleName() + ")";
    }
}
