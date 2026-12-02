package com.ceos.cgv.domain.notification.delivery;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationMessage;
import com.ceos.cgv.domain.notification.sender.NotificationSender;
import com.ceos.cgv.support.LogEventCapture;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.CannotCreateTransactionException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static com.ceos.cgv.support.LogEventCapture.keyValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 발송이 성공한 뒤의 이력 저장 실패가 어떤 모습이든 예외로 올라가지 않는지 확인한다.
 * 예외가 올라가면 컨슈머의 재시도가 같은 메시지를 다시 발송하고, 재시도를 다 쓰면 이미 나간 알림이 dead letter 로 간다.
 */
class NotificationDeliveryServiceTest {
    private final NotificationDeliveryRepository repository = mock(NotificationDeliveryRepository.class);
    private final NotificationSender sender = mock(NotificationSender.class);
    private final NotificationDeliveryService service = new NotificationDeliveryService(repository, sender,
            Clock.fixed(Instant.parse("2026-12-02T01:02:04Z"), ZoneOffset.UTC));

    @Test
    void 같은_이벤트_이력이_없는데_무결성_위반이면_발송했지만_기록하지_못한_것으로_ack_한다() {
        ReservationNotificationMessage message = message();
        when(repository.existsByEventId(message.eventId())).thenReturn(false);
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("value too long"));

        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SENT_UNRECORDED);

            assertUnrecordedError(logs, message, "integrity_violation_without_history",
                    DataIntegrityViolationException.class);
        }
        verify(sender, times(1)).send(any());
    }

    @Test
    void 무결성_위반이고_같은_이벤트_이력이_실제로_있으면_다른_곳이_기록한_것으로_본다() {
        ReservationNotificationMessage message = message();
        when(repository.existsByEventId(message.eventId())).thenReturn(false, true);
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SENT_HISTORY_CONFLICT);

            assertThat(logs.eventsNamed("notification_sent_history_conflict")).hasSize(1);
            assertThat(logs.eventsNamed("notification_sent_unrecorded")).isEmpty();
        }
        verify(sender, times(1)).send(any());
    }

    @Test
    void 충돌_뒤_이력_확인_질의까지_실패하면_기록하지_못한_것으로_본다() {
        ReservationNotificationMessage message = message();
        when(repository.existsByEventId(message.eventId()))
                .thenReturn(false)
                .thenThrow(new DataAccessResourceFailureException("connection lost"));
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SENT_UNRECORDED);

            assertUnrecordedError(logs, message, "history_check_failed_after_conflict",
                    DataAccessResourceFailureException.class);
        }
        verify(sender, times(1)).send(any());
    }

    @Test
    void 무결성_위반이_아닌_데이터_접근_실패도_예외를_올리지_않고_기록하지_못한_것으로_ack_한다() {
        ReservationNotificationMessage message = message();
        when(repository.saveAndFlush(any())).thenThrow(new DataAccessResourceFailureException("database down"));

        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SENT_UNRECORDED);

            assertUnrecordedError(logs, message, "history_save_failed", DataAccessResourceFailureException.class);
        }
        verify(sender, times(1)).send(any());
    }

    @Test
    void 커넥션을_얻지_못해_트랜잭션을_시작할_수_없는_실패도_재시도로_보내지_않는다() {
        ReservationNotificationMessage message = message();
        // 이 예외는 TransactionException 계열이라 DataAccessException 만 잡으면 새어 나간다.
        when(repository.saveAndFlush(any())).thenThrow(new CannotCreateTransactionException("no connection"));

        try (LogEventCapture logs = LogEventCapture.of(NotificationDeliveryService.class)) {
            assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SENT_UNRECORDED);

            assertUnrecordedError(logs, message, "history_save_failed", CannotCreateTransactionException.class);
        }
        verify(sender, times(1)).send(any());
    }

    @Test
    void 발송_자체가_실패하면_예외를_올리고_이력_저장을_시도하지_않는다() {
        ReservationNotificationMessage message = message();
        doThrow(new IllegalStateException("provider down")).when(sender).send(any());

        assertThatThrownBy(() -> service.deliver(message)).isInstanceOf(IllegalStateException.class);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void 이미_이력이_있으면_발송하지_않는다() {
        ReservationNotificationMessage message = message();
        when(repository.existsByEventId(message.eventId())).thenReturn(true);

        assertThat(service.deliver(message)).isEqualTo(DeliveryOutcome.SKIPPED_DUPLICATE);

        verify(sender, never()).send(any());
        verify(repository, never()).saveAndFlush(any());
    }

    private static void assertUnrecordedError(LogEventCapture logs, ReservationNotificationMessage message,
                                              String reason, Class<? extends Exception> exception) {
        assertThat(logs.eventsNamed("notification_sent_unrecorded")).hasSize(1);
        ILoggingEvent error = logs.eventsNamed("notification_sent_unrecorded").getFirst();
        assertThat(error.getLevel()).isEqualTo(Level.ERROR);
        assertThat(keyValue(error, "eventId")).isEqualTo(message.eventId());
        assertThat(keyValue(error, "reason")).isEqualTo(reason);
        assertThat(keyValue(error, "exception")).isEqualTo(exception.getName());
    }

    private static ReservationNotificationMessage message() {
        return ReservationNotificationMessage.builder().eventId(UUID.randomUUID().toString())
                .reservationId(41L).userId(8911L).confirmedAt(Instant.parse("2026-12-02T01:02:03Z")).build();
    }
}
