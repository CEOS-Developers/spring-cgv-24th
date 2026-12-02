package com.ceos.cgv.domain.notification.outbox;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationMessage;
import com.ceos.cgv.domain.reservation.event.ReservationConfirmedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.UUID;

/**
 * 예매 확정 이벤트를 결제 승인 트랜잭션 안에서 outbox 에 저장한다.
 * AFTER_COMMIT 리스너가 아니라 같은 트랜잭션에 참여해야 "예매 확정"과 "알림 발행 대기"가 함께 커밋되거나 함께 롤백된다.
 * 트랜잭션이 없으면 MANDATORY 가 예외를 던져 이벤트가 조용히 유실되지 않게 한다.
 * 저장이 실패하면 승인 트랜잭션 전체가 롤백된다. 알림 유실보다 상태 불일치를 막는 쪽을 택했다.
 */
@Component
@ConditionalOnRabbitmqDelivery
@RequiredArgsConstructor
public class NotificationOutboxWriter {
    private final NotificationOutboxRepository repository;
    private final ObjectMapper mapper;
    private final Clock clock;

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onReservationConfirmed(ReservationConfirmedEvent event) {
        ReservationNotificationMessage message = ReservationNotificationMessage.builder()
                .eventId(UUID.randomUUID().toString())
                .reservationId(event.reservationId())
                .userId(event.userId())
                .confirmedAt(event.confirmedAt())
                .build();
        repository.save(NotificationOutbox.pending(message.eventId(), NotificationOutboxEventType.RESERVATION_CONFIRMED,
                message.reservationId(), mapper.writeValueAsString(message), clock.instant()));
    }
}
