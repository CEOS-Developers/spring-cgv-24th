package com.ceos24.cgv.domain.notification.producer;

import com.ceos24.cgv.domain.payment.event.PaymentApprovedEvent;
import com.ceos24.cgv.global.config.AsyncConfig;
import com.ceos24.cgv.global.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 승인 확정이 커밋된 뒤에만 발행하고, 브로커 연결 지연이 결제 응답에 영향을 주지 않도록 별도 스레드에서 보낸다
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentNotificationProducer {

	private final RabbitTemplate rabbitTemplate;

	@Async(AsyncConfig.NOTIFICATION_EXECUTOR)
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void publish(PaymentApprovedEvent event) {
		rabbitTemplate.convertAndSend(RabbitConfig.NOTIFICATION_EXCHANGE, RabbitConfig.PAYMENT_APPROVED_ROUTING_KEY, event);
		log.info("결제 완료 알림 메시지 발행 paymentId={}", event.paymentId());
	}
}
