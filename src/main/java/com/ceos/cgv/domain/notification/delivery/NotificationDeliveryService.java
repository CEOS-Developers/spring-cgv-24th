package com.ceos.cgv.domain.notification.delivery;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationMessage;
import com.ceos.cgv.domain.notification.sender.NotificationSender;
import com.ceos.cgv.domain.notification.sender.ReservationConfirmedNotification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;

/**
 * 메시지를 중복 없이 한 번만 발송하도록 처리 이력으로 걸러낸다.
 *
 * 순서: 이력 확인 → 있으면 건너뜀 → 발송 → 이력 저장. 이 메서드에는 트랜잭션이 없다.
 * 외부 알림 API 호출은 DB 트랜잭션에 묶을 수 없고, 묶으면 느린 호출 동안 커넥션을 붙잡게 되기 때문이다.
 * 그래서 "발송은 했는데 이력을 저장하기 전에" 서버가 멈추면 메시지가 다시 전달되어 한 번 더 발송될 수 있다(at-least-once).
 * 중복 발송을 완전히 막으려면 상대 API 의 멱등 키나 발송 상태 조회가 필요하며 이 과제의 시뮬레이션에는 없다.
 *
 * 컨슈머가 하나뿐이라 이력 확인과 저장 사이에 같은 이벤트가 끼어들지 않는다. 그래도 컨슈머를 늘렸을 때를 대비해
 * 유니크 제약 위반은 "다른 곳이 먼저 처리했다"는 뜻으로 보고 오류 없이 건너뛴다.
 */
@Slf4j
@Service
@ConditionalOnRabbitmqDelivery
@RequiredArgsConstructor
public class NotificationDeliveryService {
    private final NotificationDeliveryRepository repository;
    private final NotificationSender sender;
    private final Clock clock;

    public DeliveryOutcome deliver(ReservationNotificationMessage message) {
        if (repository.existsByEventId(message.eventId())) {
            logDuplicate(message, "history_exists");
            return DeliveryOutcome.DUPLICATE_SKIPPED;
        }
        try {
            sender.send(new ReservationConfirmedNotification(
                    message.reservationId(), message.userId(), message.confirmedAt()));
        } catch (RuntimeException exception) {
            // 재시도 설정이 이 예외를 받아 다시 시도하거나 dead letter 로 보낸다. 시도마다 한 줄씩 남긴다.
            // 예외 메시지에 개인정보가 섞일 수 있어 클래스 이름만 남긴다.
            log.atWarn()
                    .addKeyValue("event", "notification_delivery_failed")
                    .addKeyValue("eventId", message.eventId())
                    .addKeyValue("reservationId", message.reservationId())
                    .addKeyValue("exception", exception.getClass().getName())
                    .log("Notification delivery attempt failed");
            throw exception;
        }
        try {
            repository.saveAndFlush(NotificationDelivery.sent(
                    message.eventId(), message.reservationId(), clock.instant()));
        } catch (DataIntegrityViolationException exception) {
            logDuplicate(message, "history_conflict_after_send");
            return DeliveryOutcome.DUPLICATE_SKIPPED;
        }
        return DeliveryOutcome.SENT;
    }

    private static void logDuplicate(ReservationNotificationMessage message, String stage) {
        log.atInfo()
                .addKeyValue("event", "notification_duplicate_skipped")
                .addKeyValue("eventId", message.eventId())
                .addKeyValue("reservationId", message.reservationId())
                .addKeyValue("stage", stage)
                .log("Notification message was already processed and is skipped");
    }
}
