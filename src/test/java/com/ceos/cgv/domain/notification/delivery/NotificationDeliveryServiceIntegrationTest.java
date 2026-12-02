package com.ceos.cgv.domain.notification.delivery;

import com.ceos.cgv.domain.notification.messaging.ReservationNotificationMessage;
import com.ceos.cgv.domain.notification.support.BrokerlessRabbitmqModeFixture;
import com.ceos.cgv.support.LogEventCapture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.UUID;

import static com.ceos.cgv.support.LogEventCapture.keyValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** 처리 이력으로 같은 이벤트를 두 번 발송하지 않는지 DB 수준에서 확인한다. 브로커는 필요 없다. */
class NotificationDeliveryServiceIntegrationTest extends BrokerlessRabbitmqModeFixture {
    @Autowired NotificationDeliveryService service;

    @Test
    void 처음_보는_이벤트는_발송하고_처리_이력_한_행을_남긴다() {
        ReservationNotificationMessage message = message();

        assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SENT);

        verify(sender, times(1)).send(any());
        assertThat(rowsFor(message)).isEqualTo(1);
    }

    @Test
    void 이미_처리한_이벤트는_발송하지_않고_이력도_늘리지_않는다() {
        ReservationNotificationMessage message = message();
        service.deliver(message);

        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SKIPPED_DUPLICATE);
            assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SKIPPED_DUPLICATE);

            assertThat(logs.eventsNamed("notification_duplicate_skipped")).hasSize(2);
            assertThat(keyValue(logs.eventsNamed("notification_duplicate_skipped").getFirst(), "eventId"))
                    .isEqualTo(message.eventId());
        }
        verify(sender, times(1)).send(any());
        assertThat(rowsFor(message)).isEqualTo(1);
    }

    @Test
    void 발송하는_동안_다른_곳이_먼저_이력을_남기면_유니크_제약_위반을_중복으로_보고_오류_없이_건너뛴다() {
        ReservationNotificationMessage message = message();
        doAnswer(invocation -> {
            jdbc.update("INSERT INTO notification_delivery(event_id, reservation_id, sent_at, created_at, updated_at)"
                    + " VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                    message.eventId(), message.reservationId());
            return invocation.callRealMethod();
        }).when(sender).send(any());

        assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SENT_HISTORY_CONFLICT);

        assertThat(rowsFor(message)).isEqualTo(1);
    }

    @Test
    void 발송한_뒤_이력_저장이_같은_이벤트_이력_없이_무결성_위반으로_실패하면_예외_없이_기록하지_못한_것으로_ack_한다() {
        ReservationNotificationMessage message = message();
        // 같은 이벤트의 이력은 없지만 이 예매 번호의 행은 DB 가 거절하게 만들어 실제 무결성 위반을 낸다.
        jdbc.execute("ALTER TABLE notification_delivery ADD CONSTRAINT ck_test_reject_reservation CHECK (reservation_id <> 41)");
        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SENT_UNRECORDED);

            assertThat(logs.eventsNamed("notification_sent_unrecorded")).hasSize(1);
            assertThat(keyValue(logs.eventsNamed("notification_sent_unrecorded").getFirst(), "reason"))
                    .isEqualTo("integrity_violation_without_history");
        } finally {
            jdbc.execute("ALTER TABLE notification_delivery DROP CONSTRAINT ck_test_reject_reservation");
        }

        verify(sender, times(1)).send(any());
        assertThat(rowsFor(message)).isZero();
    }

    @Test
    void 발송이_실패하면_이력을_남기지_않고_예외를_다시_던져_재시도할_수_있게_한다() {
        ReservationNotificationMessage message = message();
        doThrow(new IllegalStateException("provider down")).when(sender).send(any());

        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            assertThatThrownBy(() -> service.deliver(message)).isInstanceOf(IllegalStateException.class);

            assertThat(logs.eventsNamed("notification_delivery_failed")).hasSize(1);
        }
        assertThat(rowsFor(message)).isZero();
    }

    private int rowsFor(ReservationNotificationMessage message) {
        return jdbc.queryForObject("SELECT count(*) FROM notification_delivery WHERE event_id=?",
                Integer.class, message.eventId());
    }

    private static ReservationNotificationMessage message() {
        return ReservationNotificationMessage.builder().eventId(UUID.randomUUID().toString())
                .reservationId(41L).userId(8911L).confirmedAt(Instant.parse("2026-12-02T01:02:03Z")).build();
    }
}
