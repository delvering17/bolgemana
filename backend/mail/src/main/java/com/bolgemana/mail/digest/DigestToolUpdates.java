package com.bolgemana.mail.digest;

import java.util.List;

record DigestToolUpdates(String toolName, List<DigestUpdate> updates) {

    record DigestUpdate(Long summaryId, String title, String content, String sourceUrl) {
    }
}
