package com.ceos24.cgv.domain.notification.service;

import com.ceos24.cgv.domain.notification.event.PaymentCompletedEvent;
import com.ceos24.cgv.global.config.AsyncConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.transport", havingValue = "async", matchIfMissing = true)
public class PaymentNotificationListener {

    private final MailSender mailSender;

    /** 결제 트랜잭션이 커밋된 경우에만, 메일 전용 스레드에서 실행된다. */
    @Async(AsyncConfig.MAIL_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        log.info("mail_requested paymentId={}", event.paymentId());
        mailSender.sendPaymentCompleted(event);
    }
}
