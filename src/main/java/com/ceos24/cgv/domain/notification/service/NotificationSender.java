package com.ceos24.cgv.domain.notification.service;

import com.ceos24.cgv.domain.payment.event.PaymentApprovedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

// 알림톡·메일 같은 외부 발송 API를 대신한다. 외부 호출 지연은 notification.latency로 재현한다
@Slf4j
@Component
public class NotificationSender {

	private final Duration latency;

	public NotificationSender(@Value("${notification.latency:2s}") Duration latency) {
		this.latency = latency;
	}

	public void sendPaymentApproved(PaymentApprovedEvent event) {
		try {
			Thread.sleep(latency);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("알림 발송 중 인터럽트 paymentId=" + event.paymentId(), e);
		}
		log.info("결제 완료 알림 발송 paymentId={} userId={} reservationId={} orderId={}", event.paymentId(), event.userId(),
				event.reservationId(), event.orderId());
	}
}
