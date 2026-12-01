package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationConfirmedEvent;
import com.ceos24.cgv.global.client.NotificationClient;
import com.ceos24.cgv.global.config.AsyncConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

// 결제 응답은 알림을 기다리지 않는다. 알림이 늦거나 실패해도 예매는 확정됐고, 회원은 내 예매에서 볼 수 있다.
// 커밋 뒤에 보낸다. 확정이 롤백됐는데 티켓이 가면 안 된다.
// ReservationService 안에 두지 않는 이유: 같은 클래스 안의 호출은 프록시를 거치지 않아 @Async가 무시된다.
@Component
@RequiredArgsConstructor
public class ReservationTicketNotifier {

    private final NotificationClient notificationClient;

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener
    public void sendTicket(ReservationConfirmedEvent event) {
        notificationClient.send(event.userId(), event.ticketMessage());
    }
}
