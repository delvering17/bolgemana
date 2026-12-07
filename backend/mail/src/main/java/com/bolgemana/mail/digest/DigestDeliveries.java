package com.bolgemana.mail.digest;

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
import com.bolgemana.mail.digest.DigestToolUpdates.DigestUpdate;
import com.bolgemana.time.KoreanTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
class DigestDeliveries {

    private static final Logger log = LoggerFactory.getLogger(DigestDeliveries.class);

    private final SubscriberRepository subscribers;
    private final UpdateSummaryRepository summaries;
    private final DailyMailDeliveryRepository deliveries;
    private final ToolRepository tools;

    DigestDeliveries(SubscriberRepository subscribers, UpdateSummaryRepository summaries,
                     DailyMailDeliveryRepository deliveries, ToolRepository tools) {
        this.subscribers = subscribers;
        this.summaries = summaries;
        this.deliveries = deliveries;
        this.tools = tools;
    }

    @Transactional
    public Optional<ReservedEmail> reserve(Long subscriberId, LocalDate date) {
        Subscriber subscriber = subscribers.findByIdForUpdate(subscriberId).orElse(null);
        if (subscriber == null || subscriber.getStatus() != SubscriberStatus.ACTIVE) {
            return Optional.empty();
        }

        DailyMailDelivery delivery = deliveries.findBySubscriberIdAndDigestDate(subscriberId, date).orElse(null);
        if (delivery != null && delivery.getStatus() == DeliveryStatus.PENDING) {
            log.warn("[다이제스트] SMTP 결과가 기록되지 않은 발송 deliveryId={}, date={}", delivery.getId(), date);
            return Optional.empty();
        }
        if (delivery != null && delivery.getStatus() == DeliveryStatus.SENT) {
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
        List<DigestToolUpdates> selectedUpdates = new ArrayList<>();
        for (Map.Entry<Long, List<UpdateSummary>> toolUpdates : updatesByTool.entrySet()) {
            Tool tool = toolsById.get(toolUpdates.getKey());
            if (tool == null) {
                continue;
            }

            List<DigestUpdate> updates = new ArrayList<>();
            for (UpdateSummary summary : toolUpdates.getValue()) {
                summaryIds.add(summary.getId());
                updates.add(new DigestUpdate(summary.getTitle(), summary.getContent(), summary.getSourceUrl()));
            }
            selectedUpdates.add(new DigestToolUpdates(tool.getDisplayName(), updates));
        }
        if (selectedUpdates.isEmpty()) {
            return Optional.empty();
        }

        if (delivery == null) {
            delivery = deliveries.save(DailyMailDelivery.reserve(subscriberId, date, summaryIds, KoreanTime.now()));
        } else {
            delivery.reserve(summaryIds);
        }

        return Optional.of(new ReservedEmail(delivery.getId(), subscriberId, subscriber.getEmail(),
                subscriber.getManageToken(), List.copyOf(summaryIds), List.copyOf(selectedUpdates)));
    }

    @Transactional
    public boolean startSending(ReservedEmail email) {
        return subscribers.findByIdForUpdate(email.subscriberId())
                .filter(subscriber -> subscriber.getStatus() == SubscriberStatus.ACTIVE)
                .flatMap(subscriber -> deliveries.findByIdForUpdate(email.deliveryId()))
                .map(delivery -> delivery.startSending(email.summaryIds()))
                .orElse(false);
    }

    @Transactional
    public void sent(Long id) {
        pendingForUpdate(id).sent(KoreanTime.now());
    }

    @Transactional
    public void failed(Long id, String reason) {
        pendingForUpdate(id).failed(reason);
    }

    @Transactional
    public void reconcile(Long id, boolean delivered) {
        DailyMailDelivery delivery = pendingForUpdate(id);
        if (delivered) {
            // SMTP 수락은 확인됐지만 정확한 수락 시각을 기록하지 못한 건이다.
            delivery.sent(null);
        } else {
            delivery.failed("SMTP에서 수락되지 않은 것으로 확인됨");
        }
    }

    private DailyMailDelivery pendingForUpdate(Long id) {
        return deliveries.findByIdForUpdate(id)
                .filter(delivery -> delivery.getStatus() == DeliveryStatus.PENDING)
                .orElseThrow(() -> new IllegalStateException("SMTP 결과를 기록할 수 없는 발송입니다. deliveryId=" + id));
    }

    record ReservedEmail(Long deliveryId, Long subscriberId, String recipient, String manageToken,
                         List<Long> summaryIds, List<DigestToolUpdates> updates) {
    }
}
