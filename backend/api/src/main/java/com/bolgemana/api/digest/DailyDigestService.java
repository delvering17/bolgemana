package com.bolgemana.api.digest;

import com.bolgemana.domain.DailyMailDelivery;
import com.bolgemana.domain.DailyMailDeliveryRepository;
import com.bolgemana.domain.DeliveryStatus;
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

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(propagation = Propagation.NEVER)
public class DailyDigestService {

    private static final Logger log = LoggerFactory.getLogger(DailyDigestService.class);

    private final SubscriberRepository subscribers;
    private final UpdateSummaryRepository summaries;
    private final DailyMailDeliveryRepository deliveries;
    private final ToolRepository tools;
    private final TransactionTemplate transactions;
    private final DigestMail mail;
    private final Clock clock;

    DailyDigestService(SubscriberRepository subscribers, UpdateSummaryRepository summaries,
                       DailyMailDeliveryRepository deliveries, ToolRepository tools,
                       TransactionTemplate transactions, DigestMail mail, Clock clock) {
        this.subscribers = subscribers;
        this.summaries = summaries;
        this.deliveries = deliveries;
        this.tools = tools;
        this.transactions = transactions;
        this.mail = mail;
        this.clock = clock;
    }

    public Result sendToday() {
        return sendFor(KoreanTime.today(clock));
    }

    public Result sendFor(LocalDate date) {
        int sent = 0;
        int skipped = 0;
        int failed = 0;
        for (Long subscriberId : subscribers.findDigestRecipientIds(date)) {
            try {
                var draft = transactions.execute(status -> claim(subscriberId, date));
                if (draft.isEmpty()) {
                    skipped++;
                } else {
                    send(draft.orElseThrow(), date);
                    sent++;
                }
            } catch (RuntimeException e) {
                failed++;
                log.warn("[다이제스트] 구독자 발송 처리 실패 subscriberId={}, date={}, reason={}",
                        subscriberId, date, e.getClass().getSimpleName());
            }
        }
        return new Result(sent, skipped, failed);
    }

    private Optional<Draft> claim(Long subscriberId, LocalDate date) {
        // 같은 구독자의 발송 선점과 구독 변경을 한 행에서 직렬화한다.
        var subscriber = subscribers.findByIdForUpdate(subscriberId).orElse(null);
        if (subscriber == null || subscriber.getStatus() != SubscriberStatus.ACTIVE) {
            return Optional.empty();
        }

        var delivery = deliveries.findBySubscriberIdAndDigestDate(subscriberId, date).orElse(null);
        if (delivery != null && delivery.getStatus() != DeliveryStatus.FAILED) {
            return Optional.empty();
        }

        var entriesByTool = summaries.findDigestEntries(subscriberId, date).stream()
                .filter(entry -> !entry.getContent().isBlank())
                .collect(Collectors.groupingBy(UpdateSummary::getToolId, LinkedHashMap::new, Collectors.toList()));
        var toolsById = tools.findAllById(entriesByTool.keySet()).stream()
                .collect(Collectors.toMap(Tool::getId, Function.identity()));
        entriesByTool.keySet().retainAll(toolsById.keySet());
        if (entriesByTool.isEmpty()) {
            return Optional.empty();
        }

        var summaryIds = entriesByTool.values().stream().flatMap(List::stream).map(UpdateSummary::getId).toList();
        if (delivery == null) {
            delivery = deliveries.save(DailyMailDelivery.claim(subscriberId, date, summaryIds, KoreanTime.now(clock)));
        } else {
            delivery.retry(summaryIds);
        }

        var sections = entriesByTool.entrySet().stream()
                .map(entry -> new DigestMail.Section(toolsById.get(entry.getKey()).getDisplayName(),
                        entry.getValue().stream().map(DigestMail.Entry::from).toList()))
                .toList();
        return Optional.of(new Draft(delivery.getId(), subscriber.getEmail(), subscriber.getManageToken(), sections));
    }

    private void send(Draft draft, LocalDate date) {
        try {
            mail.send(date, draft.email(), draft.manageToken(), draft.sections());
        } catch (RuntimeException e) {
            transactions.executeWithoutResult(status -> deliveries.findById(draft.deliveryId()).orElseThrow()
                    .failed(e.getClass().getSimpleName()));
            throw e;
        }
        transactions.executeWithoutResult(status -> deliveries.findById(draft.deliveryId()).orElseThrow()
                .sent(KoreanTime.now(clock)));
    }

    public record Result(int sent, int skipped, int failed) {
    }

    private record Draft(Long deliveryId, String email, String manageToken, List<DigestMail.Section> sections) {
    }
}
