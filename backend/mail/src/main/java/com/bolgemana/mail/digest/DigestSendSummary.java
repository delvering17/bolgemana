package com.bolgemana.mail.digest;

import java.util.List;

public record DigestSendSummary(int sentCount, int skippedCount, int failedCount, List<Long> unconfirmedDeliveryIds) {

    public boolean requiresAttention() {
        return failedCount > 0 || !unconfirmedDeliveryIds.isEmpty();
    }
}
