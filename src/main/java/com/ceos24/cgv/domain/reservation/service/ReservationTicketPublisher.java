package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationConfirmedEvent;
import com.ceos24.cgv.global.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// Producer. 알림을 보내지 않고 브로커에 맡기기만 한다. 보내는 일은 ReservationTicketConsumer가 한다.
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.transport", havingValue = "rabbitmq", matchIfMissing = true)
public class ReservationTicketPublisher implements ReservationTicketSender {

    // 브로커가 디스크에 쓴 뒤 확인을 준다. 이보다 늦으면 실패로 보고 로그를 남긴다.
    private static final long CONFIRM_TIMEOUT_MS = 5_000;

    private final RabbitTemplate rabbitTemplate;

    // confirm을 기다려야 브로커가 정말 받았는지 안다. 보내기만 하면 연결이 끊긴 순간의 메시지가 소리 없이 사라진다.
    // 기다리는 동안 막히는 것은 알림 풀 스레드라 결제 응답과는 무관하다.
    @Override
    public void send(ReservationConfirmedEvent event) {
        rabbitTemplate.invoke(template -> {
            template.convertAndSend(RabbitConfig.NOTIFICATION_EXCHANGE, RabbitConfig.RESERVATION_CONFIRMED_KEY, event);
            template.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS);
            return null;
        });
    }
}
