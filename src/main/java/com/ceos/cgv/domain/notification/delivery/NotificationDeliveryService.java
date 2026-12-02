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
 * 발송이 성공한 뒤의 이력 저장 실패는 예외로 올리지 않는다. 예외를 올리면 컨슈머의 재시도가 같은 메시지를 다시 발송하고,
 * 재시도를 다 쓰면 이미 나간 알림이 dead letter 로 간다. 저장 실패는 결과와 로그로만 남기고 메시지는 ack 한다.
 * - 유니크 제약 위반이고 같은 eventId 의 이력이 실제로 있으면 다른 곳이 먼저 기록한 것이다(SENT_HISTORY_CONFLICT).
 * - 그 밖의 모든 실패는 "발송했지만 기록하지 못함"이다(SENT_UNRECORDED). DB 가 내려가 커넥션을 못 얻는 경우는
 *   DataAccessException 이 아니라 트랜잭션 예외로 나타나므로 RuntimeException 전체를 이 경우로 본다.
 *
 * 컨슈머가 하나뿐이라 이력 확인과 저장 사이에 같은 이벤트가 끼어들지 않는다. 그래도 컨슈머를 늘렸을 때를 대비해
 * 유니크 제약 위반을 위와 같이 구분한다.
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
            return DeliveryOutcome.SKIPPED_DUPLICATE;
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
        return recordSent(message);
    }

    /** 발송을 마친 뒤 이력을 저장한다. 여기서는 어떤 실패도 호출자에게 올리지 않는다. */
    private DeliveryOutcome recordSent(ReservationNotificationMessage message) {
        try {
            repository.saveAndFlush(NotificationDelivery.sent(
                    message.eventId(), message.reservationId(), clock.instant()));
            return DeliveryOutcome.SENT;
        } catch (DataIntegrityViolationException exception) {
            return resolveConflict(message, exception);
        } catch (RuntimeException exception) {
            logUnrecorded(message, "history_save_failed", exception);
            return DeliveryOutcome.SENT_UNRECORDED;
        }
    }

    private DeliveryOutcome resolveConflict(ReservationNotificationMessage message,
                                            DataIntegrityViolationException conflict) {
        boolean recordedElsewhere;
        try {
            recordedElsewhere = repository.existsByEventId(message.eventId());
        } catch (RuntimeException exception) {
            logUnrecorded(message, "history_check_failed_after_conflict", exception);
            return DeliveryOutcome.SENT_UNRECORDED;
        }
        if (recordedElsewhere) {
            log.atWarn()
                    .addKeyValue("event", "notification_sent_history_conflict")
                    .addKeyValue("eventId", message.eventId())
                    .addKeyValue("reservationId", message.reservationId())
                    .log("Notification was sent but another consumer had already recorded the same event");
            return DeliveryOutcome.SENT_HISTORY_CONFLICT;
        }
        // 유니크 제약 위반이 아닌 무결성 위반(열 길이 초과, NOT NULL 등)이다. 같은 이벤트의 이력은 없다.
        logUnrecorded(message, "integrity_violation_without_history", conflict);
        return DeliveryOutcome.SENT_UNRECORDED;
    }

    private static void logUnrecorded(ReservationNotificationMessage message, String reason, RuntimeException exception) {
        // 예외 메시지에 개인정보가 섞일 수 있어 클래스 이름만 남긴다.
        log.atError()
                .addKeyValue("event", "notification_sent_unrecorded")
                .addKeyValue("eventId", message.eventId())
                .addKeyValue("reservationId", message.reservationId())
                .addKeyValue("reason", reason)
                .addKeyValue("exception", exception.getClass().getName())
                .log("Notification was sent but its history could not be saved; a redelivery would send it again");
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
