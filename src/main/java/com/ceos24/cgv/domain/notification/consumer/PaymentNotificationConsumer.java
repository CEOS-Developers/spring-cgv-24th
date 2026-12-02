package com.ceos24.cgv.domain.notification.consumer;

import com.ceos24.cgv.domain.notification.service.PaymentNotificationService;
import com.ceos24.cgv.domain.payment.event.PaymentApprovedEvent;
import com.ceos24.cgv.global.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentNotificationConsumer {

	public static final String LISTENER_ID = "paymentNotificationConsumer";

	private final PaymentNotificationService paymentNotificationService;

	@RabbitListener(id = LISTENER_ID, queues = RabbitConfig.PAYMENT_APPROVED_QUEUE)
	public void consume(PaymentApprovedEvent event) {
		paymentNotificationService.sendOnce(event);
	}
}
