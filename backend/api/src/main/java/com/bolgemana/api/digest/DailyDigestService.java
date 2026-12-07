package com.bolgemana.api.digest;

import com.bolgemana.domain.DailyMailDelivery;
import com.bolgemana.domain.DailyMailDeliveryRepository;
import com.bolgemana.domain.DeliveryStatus;
import com.bolgemana.domain.Subscriber;
import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.domain.SubscriberStatus;
import com.bolgemana.domain.Tool;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.domain.UpdateSummary;
import com.bolgemana.domain.UpdateSummaryRepository;
import com.bolgemana.time.KoreanTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(propagation = Propagation.NEVER)
class DailyDigestService {

    private static final Logger log = LoggerFactory.getLogger(DailyDigestService.class);

    private final SubscriberRepository subscribers;
    private final UpdateSummaryRepository summaries;
    private final DailyMailDeliveryRepository deliveries;
    private final ToolRepository tools;
    private final TransactionTemplate transactions;
    private final DigestMail mail;

    DailyDigestService(SubscriberRepository subscribers, UpdateSummaryRepository summaries,
                       DailyMailDeliveryRepository deliveries, ToolRepository tools,
                       TransactionTemplate transactions, DigestMail mail) {
        this.subscribers = subscribers;
        this.summaries = summaries;
        this.deliveries = deliveries;
        this.tools = tools;
        this.transactions = transactions;
        this.mail = mail;
    }

    public DigestSendSummary sendToday() {
        return sendFor(KoreanTime.today());
    }

    public DigestSendSummary sendFor(LocalDate date) {
        int sent = 0;
        int skipped = 0;
        int failed = 0;
        for (Long subscriberId : subscribers.findDigestRecipientIds(date)) {
            try {
                Optional<PendingDigestEmail> pendingEmail = transactions.execute(status -> claimDelivery(subscriberId, date));
                if (pendingEmail.isEmpty()) {
                    skipped++;
                    continue;
                }
                sendEmail(pendingEmail.orElseThrow(), date);
                sent++;
            } catch (RuntimeException e) {
                failed++;
                log.warn("[다이제스트] 구독자 발송 처리 실패 subscriberId={}, date={}, reason={}",
                        subscriberId, date, e.getClass().getSimpleName());
            }
        }
        return new DigestSendSummary(sent, skipped, failed);
    }

    private Optional<PendingDigestEmail> claimDelivery(Long subscriberId, LocalDate date) {
        // 같은 구독자의 발송 선점과 구독 변경을 한 행에서 직렬화한다.
        Subscriber subscriber = subscribers.findByIdForUpdate(subscriberId).orElse(null);
        if (subscriber == null || subscriber.getStatus() != SubscriberStatus.ACTIVE) {
            return Optional.empty();
        }

        DailyMailDelivery delivery = deliveries.findBySubscriberIdAndDigestDate(subscriberId, date).orElse(null);
        if (delivery != null && delivery.getStatus() != DeliveryStatus.FAILED) {
            return Optional.empty();
        }

        Map<Long, List<UpdateSummary>> updatesByTool = summaries.findDigestEntries(subscriberId, date).stream()
                .filter(entry -> !entry.getContent().isBlank())
                .collect(Collectors.groupingBy(UpdateSummary::getToolId, LinkedHashMap::new, Collectors.toList()));
        if (updatesByTool.isEmpty()) {
            return Optional.empty();
        }

        Map<Long, Tool> toolsById = tools.findAllById(updatesByTool.keySet()).stream()
                .collect(Collectors.toMap(Tool::getId, Function.identity()));
        List<Long> summaryIds = new ArrayList<>();
        List<DigestMail.ToolSection> sections = new ArrayList<>();
        for (Map.Entry<Long, List<UpdateSummary>> toolUpdates : updatesByTool.entrySet()) {
            Tool tool = toolsById.get(toolUpdates.getKey());
            if (tool == null) {
                continue;
            }

            List<DigestMail.UpdateEntry> updates = new ArrayList<>();
            for (UpdateSummary summary : toolUpdates.getValue()) {
                summaryIds.add(summary.getId());
                updates.add(DigestMail.UpdateEntry.from(summary));
            }
            sections.add(new DigestMail.ToolSection(tool.getDisplayName(), updates));
        }
        if (sections.isEmpty()) {
            return Optional.empty();
        }

        if (delivery == null) {
            delivery = deliveries.save(DailyMailDelivery.claim(subscriberId, date, summaryIds, KoreanTime.now()));
        } else {
            delivery.retry(summaryIds);
        }

        return Optional.of(new PendingDigestEmail(delivery.getId(), subscriber.getEmail(), subscriber.getManageToken(), sections));
    }

    private void sendEmail(PendingDigestEmail email, LocalDate date) {
        try {
            mail.send(date, email.recipient(), email.manageToken(), email.sections());
        } catch (RuntimeException e) {
            transactions.executeWithoutResult(status -> deliveries.findById(email.deliveryId()).orElseThrow()
                    .failed(e.getClass().getSimpleName()));
            throw e;
        }
        transactions.executeWithoutResult(status -> deliveries.findById(email.deliveryId()).orElseThrow()
                .sent(KoreanTime.now()));
    }

    private record PendingDigestEmail(Long deliveryId, String recipient, String manageToken,
                                      List<DigestMail.ToolSection> sections) {
    }
}
