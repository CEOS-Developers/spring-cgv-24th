package com.ceos24.springboot.notification.listener;

import com.ceos24.springboot.notification.event.PaymentCompletedEvent;
import com.ceos24.springboot.notification.service.AsyncNotificationService;
import com.ceos24.springboot.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@Profile("async-lab")
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "cgv.notification.messaging",
        havingValue = "false",
        matchIfMissing = true
)
public class PaymentEventListener {

    private final NotificationService notificationService;
    private final AsyncNotificationService asyncNotificationService;

    @Value("${cgv.notification.async:false}")
    private boolean async;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handle(PaymentCompletedEvent event) {
        try {
            if (async) {
                asyncNotificationService.createNotification(
                        event.paymentId()
                );
            } else {
                notificationService.createNotification(
                        event.paymentId()
                );
            }
        } catch (Exception e) {
            log.error("[알림 실행 또는 제출 실패] paymentId={}",
                    event.paymentId(), e);
        }
    }
}