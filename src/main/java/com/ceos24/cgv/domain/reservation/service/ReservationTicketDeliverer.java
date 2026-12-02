package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationTicketDelivery;
import com.ceos24.cgv.global.client.NotificationClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

// 선점 → 발송 → 결과 기록. 브로커 소비자(ReservationTicketConsumer)와 브로커 없는 운영(ReservationTicketDirectSender)이 함께 쓴다.
// @Transactional을 붙이지 않는다. 붙이면 선점·기록이 바깥 트랜잭션에 합류해 발송 2초 동안 커넥션을 쥐고,
// 선점 결과가 커밋되지 않아 같은 알림을 받은 다른 소비자도 선점에 성공한다.
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationTicketDeliverer {

    private final ReservationTicketNotificationService notificationService;
    private final NotificationClient notificationClient;

    public void deliver(Long notificationId) {
        Optional<ReservationTicketDelivery> claimed = notificationService.claim(notificationId);
        if (claimed.isEmpty()) {
            log.info("[Notification] 이미 보냈거나 보내는 중이라 건너뜀 notificationId={}", notificationId);
            return;
        }
        ReservationTicketDelivery delivery = claimed.get();
        try {
            notificationClient.send(delivery.userId(), delivery.message());
        } catch (RuntimeException e) {
            // 실패를 남기고 다시 던진다. 던져야 브로커가 재시도하고, 다 쓰면 DLQ로 옮긴다.
            notificationService.markFailed(notificationId, e);
            log.warn("[Notification] 발송 실패 notificationId={} attempt={} reason={}",
                    notificationId, delivery.attempt(), e.getMessage());
            throw e;
        }
        notificationService.markSent(notificationId);
    }
}
