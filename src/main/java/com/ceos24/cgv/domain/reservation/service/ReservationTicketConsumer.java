package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationTicketMessage;
import com.ceos24.cgv.global.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// Consumer. 정상 반환해야 ack되어 큐에서 지워진다. 예외가 나면 재시도하고, 다 실패하면 DLQ로 간다(application.yaml).
// 같은 메시지가 여러 번 와도(브로커 재배달, 즉시 발행과 릴레이의 중복) 알림 행 선점이 한 번만 보내게 한다.
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.transport", havingValue = "rabbitmq", matchIfMissing = true)
public class ReservationTicketConsumer {

    public static final String LISTENER_ID = "reservationTicketConsumer";

    private final ReservationTicketDeliverer deliverer;

    @RabbitListener(id = LISTENER_ID, queues = RabbitConfig.RESERVATION_TICKET_QUEUE)
    public void consume(ReservationTicketMessage message) {
        deliverer.deliver(message.notificationId());
    }
}
