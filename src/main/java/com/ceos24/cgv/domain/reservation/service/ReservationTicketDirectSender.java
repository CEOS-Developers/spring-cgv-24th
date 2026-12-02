package com.ceos24.cgv.domain.reservation.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// 브로커가 없는 운영(EC2 1GB)용. 발행 대신 소비자와 같은 처리(선점 → 발송 → 기록)를 바로 한다.
// 알림 행이 남아 있어 서버가 죽어도 릴레이가 다시 보낸다.
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.transport", havingValue = "direct")
public class ReservationTicketDirectSender implements ReservationTicketSender {

    private final ReservationTicketDeliverer deliverer;

    @Override
    public void send(Long notificationId) {
        deliverer.deliver(notificationId);
    }
}
