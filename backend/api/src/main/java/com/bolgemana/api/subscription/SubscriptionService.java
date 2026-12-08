package com.bolgemana.api.subscription;

import com.bolgemana.domain.Subscriber;
import com.bolgemana.domain.SubscriberRepository;
import com.bolgemana.domain.SubscriberStatus;
import com.bolgemana.time.KoreanTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
class SubscriptionService {

    private final SubscriberRepository subscribers;
    private final SubscriberToolSelection toolSelection;

    SubscriptionService(SubscriberRepository subscribers, SubscriberToolSelection toolSelection) {
        this.subscribers = subscribers;
        this.toolSelection = toolSelection;
    }

    @Transactional(readOnly = true)
    public SubscriptionSettings findSettings(String token) {
        Subscriber subscriber = subscribers.findByManageToken(SubscriptionTokens.requireValid(token))
                .orElseThrow(SubscriptionService::invalidManageToken);
        List<Long> toolIds = toolSelection.findToolIds(subscriber.getId());
        return new SubscriptionSettings(subscriber.getEmail(), subscriber.getStatus(), toolIds);
    }

    @Transactional
    public void changeSelection(String token, List<Long> toolIds) {
        Subscriber subscriber = findSubscriberForManagement(token);
        if (subscriber.getStatus() == SubscriberStatus.UNSUBSCRIBED) {
            throw new SubscriptionException(SubscriptionError.SUBSCRIPTION_INACTIVE);
        }

        Set<Long> selection = toolSelection.validate(toolIds);
        toolSelection.replace(subscriber.getId(), selection);
    }

    @Transactional
    public void unsubscribe(String token) {
        Subscriber subscriber = findSubscriberForManagement(token);
        if (subscriber.getStatus() != SubscriberStatus.UNSUBSCRIBED) {
            subscriber.unsubscribe(KoreanTime.now());
        }
    }

    private Subscriber findSubscriberForManagement(String token) {
        return subscribers.findByManageTokenForUpdate(SubscriptionTokens.requireValid(token))
                .orElseThrow(SubscriptionService::invalidManageToken);
    }

    private static SubscriptionException invalidManageToken() {
        return new SubscriptionException(SubscriptionError.INVALID_MANAGE_TOKEN);
    }

    record SubscriptionSettings(String email, SubscriberStatus status, List<Long> toolIds) {
    }
}
