package com.ceos24.cgv.domain.notification.service;

import com.ceos24.cgv.domain.notification.repository.NotificationHistoryRepository;
import com.ceos24.cgv.domain.payment.event.PaymentApprovedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentNotificationService {

	private final NotificationHistoryRepository notificationHistoryRepository;
	private final NotificationSender notificationSender;
	private final Clock clock;

	// 처리 기록을 먼저 선점하고 발송한다. 발송이 실패하면 기록도 롤백돼 재전달된 메시지가 다시 발송할 수 있다.
	// 발송하는 동안 DB 연결을 잡고 있으므로 Consumer 동시 처리 수만큼 커넥션을 쓴다
	@Transactional
	public void sendOnce(PaymentApprovedEvent event) {
		if (notificationHistoryRepository.insertIfAbsent(event.paymentId(), Instant.now(clock)) == 0) {
			log.info("이미 처리된 결제 완료 알림 건너뜀 paymentId={}", event.paymentId());
			return;
		}
		notificationSender.sendPaymentApproved(event);
	}
}
