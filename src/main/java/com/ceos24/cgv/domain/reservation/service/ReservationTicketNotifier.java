package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationTicketMessage;
import com.ceos24.cgv.global.config.AsyncConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

// 커밋 직후 바로 보낸다. 알림 행은 이미 확정과 함께 커밋됐으므로, 여기서 실패하거나 서버가 죽어도 릴레이가 다시 보낸다.
// 결제 응답은 기다리지 않는다. 브로커가 죽어 있으면 발행이 막히거나 예외가 나는데, 요청 스레드에서 하면
// 그 예외가 이미 확정된 결제를 "결과 모름"으로 응답하게 만든다.
// ReservationService 안에 두지 않는 이유: 같은 클래스 안의 호출은 프록시를 거치지 않아 @Async가 무시된다.
@Component
@RequiredArgsConstructor
public class ReservationTicketNotifier {

    private final ReservationTicketSender ticketSender;

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener
    public void sendTicket(ReservationTicketMessage message) {
        ticketSender.send(message.notificationId());
    }
}
