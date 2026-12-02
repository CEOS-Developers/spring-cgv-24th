package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationConfirmedEvent;
import com.ceos24.cgv.global.client.NotificationClient;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// 브로커가 없는 운영(EC2 1GB)용. 알림 풀 스레드에서 바로 보낸다. 서버가 죽으면 대기 중 알림이 사라지는 한계가 그대로다.
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.transport", havingValue = "direct")
public class ReservationTicketDirectSender implements ReservationTicketSender {

    private final NotificationClient notificationClient;

    @Override
    public void send(ReservationConfirmedEvent event) {
        notificationClient.send(event.userId(), event.ticketMessage());
    }
}
