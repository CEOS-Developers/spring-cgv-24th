package com.ceos24.cgv.domain.notification.listener;

import com.ceos24.cgv.domain.notification.service.NotificationSender;
import com.ceos24.cgv.domain.payment.event.PaymentApprovedEvent;
import com.ceos24.cgv.global.config.AsyncConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 승인 확정이 커밋된 뒤에만 알림을 보내고, 발송 지연·실패가 결제 응답에 영향을 주지 않도록 별도 스레드에서 처리한다
@Component
@RequiredArgsConstructor
public class PaymentNotificationListener {

	private final NotificationSender notificationSender;

	@Async(AsyncConfig.NOTIFICATION_EXECUTOR)
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onPaymentApproved(PaymentApprovedEvent event) {
		notificationSender.sendPaymentApproved(event);
	}
}
