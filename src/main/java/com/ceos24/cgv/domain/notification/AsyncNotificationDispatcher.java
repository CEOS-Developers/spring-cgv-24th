package com.ceos24.cgv.domain.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "notification", name = "transport", havingValue = "async", matchIfMissing = true)
public class AsyncNotificationDispatcher implements NotificationDispatcher {
    private final AsyncNotificationWorker worker;

    @Override
    public void dispatch(String orderId) {
        worker.deliver(NotificationEvent.confirmed(orderId));
    }
}
