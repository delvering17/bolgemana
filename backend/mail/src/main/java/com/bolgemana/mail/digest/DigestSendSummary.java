package com.bolgemana.mail.digest;

import java.util.List;

record DigestSendSummary(int sentCount, int skippedCount, int failedCount, List<Long> unconfirmedDeliveryIds) {

    DigestSendSummary {
        unconfirmedDeliveryIds = List.copyOf(unconfirmedDeliveryIds);
    }

    boolean requiresAttention() {
        return failedCount > 0 || !unconfirmedDeliveryIds.isEmpty();
    }
}
