package com.bolgemana.mail.digest;

import com.bolgemana.support.error.BaseException;

final class DigestDeliveryException extends BaseException {

    enum Stage {
        MESSAGE_PREPARATION,
        SMTP_SEND,
        RESULT_WRITE
    }

    private final Long deliveryId;

    DigestDeliveryException(Long deliveryId, Stage stage, RuntimeException cause) {
        super("DIGEST_" + stage.name() + "_FAILED", "뉴스레터 발송 처리 실패", cause);
        this.deliveryId = deliveryId;
    }

    Long deliveryId() {
        return deliveryId;
    }

    String diagnostic() {
        return getErrorCode() + " (" + getCause().getClass().getSimpleName() + ")";
    }
}
