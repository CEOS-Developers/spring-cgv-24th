package com.spring_cgv_24th.domain.notification.event;

import com.spring_cgv_24th.domain.notification.messaging.RabbitNotifications;
import com.spring_cgv_24th.domain.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnBooleanProperty(name = "cgv.notification.enabled", matchIfMissing = true)
public class NotificationEventListener {

    private final NotificationService notifications;
    private final ObjectProvider<RabbitNotifications> rabbitNotifications;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(NotificationEvent event) {
        try {
            RabbitNotifications rabbit = rabbitNotifications.getIfAvailable();
            if (rabbit != null) {
                rabbit.publishAsync(event);
            } else {
                notifications.processAsync(event);
            }
        } catch (RuntimeException error) {
            log.error("커밋 이후 알림 제출 실패 eventId={}", event.eventId(), error);
        }
    }
}
