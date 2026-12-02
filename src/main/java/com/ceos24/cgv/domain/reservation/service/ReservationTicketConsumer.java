package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationConfirmedEvent;
import com.ceos24.cgv.global.client.NotificationClient;
import com.ceos24.cgv.global.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// Consumer. 정상 반환해야 ack되어 큐에서 지워진다. 예외가 나면 재시도하고, 다 실패하면 DLQ로 간다(application.yaml).
// 처리 중 서버가 죽으면 ack 전이라 브로커가 다시 배달한다. 그래서 같은 알림이 두 번 갈 수 있다.
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.transport", havingValue = "rabbitmq", matchIfMissing = true)
public class ReservationTicketConsumer {

    public static final String LISTENER_ID = "reservationTicketConsumer";

    private final NotificationClient notificationClient;

    @RabbitListener(id = LISTENER_ID, queues = RabbitConfig.RESERVATION_TICKET_QUEUE)
    public void consume(ReservationConfirmedEvent event) {
        notificationClient.send(event.userId(), event.ticketMessage());
    }
}
