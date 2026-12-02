package com.ceos.cgv.domain.notification.outbox.relay;

import ch.qos.logback.classic.spi.ILoggingEvent;
import com.ceos.cgv.domain.notification.config.NotificationOutboxProperties;
import com.ceos.cgv.domain.notification.messaging.NotificationPublishException;
import com.ceos.cgv.domain.notification.messaging.NotificationPublishFailure;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationMessage;
import com.ceos.cgv.domain.notification.outbox.NotificationOutbox;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxEventType;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxRepository;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxStatus;
import com.ceos.cgv.domain.notification.support.BrokerlessRabbitmqModeFixture;
import com.ceos.cgv.support.LogEventCapture;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static com.ceos.cgv.support.LogEventCapture.keyValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** 릴레이가 발행 결과를 outbox 에 어떻게 기록하는지 확인한다. 브로커 발행자는 목이라 Docker 가 필요 없다. */
class NotificationOutboxRelayIntegrationTest extends BrokerlessRabbitmqModeFixture {
    @Autowired NotificationOutboxRelay relay;
    @Autowired NotificationOutboxRepository repository;
    @Autowired NotificationOutboxProperties properties;

    @Test
    void 발행이_실패하면_PENDING으로_남아_백오프_뒤에_다시_시도하고_성공하면_PUBLISHED가_된다() {
        NotificationOutbox saved = pending(41L);
        doThrow(new NotificationPublishException("broker down", NotificationPublishFailure.PERMANENT)).when(publisher).publish(any());
        Instant beforeFirstTry = Instant.now();

        assertThat(relay.relayPending()).isZero();

        NotificationOutbox afterFailure = repository.findById(saved.getId()).orElseThrow();
        assertThat(afterFailure.getStatus()).isEqualTo(NotificationOutboxStatus.PENDING);
        assertThat(afterFailure.getAttemptCount()).isEqualTo(1);
        assertThat(afterFailure.getNextAttemptAt()).isAfterOrEqualTo(beforeFirstTry.plus(properties.initialBackoff()));
        assertThat(afterFailure.getLastError()).contains("NotificationPublishException").contains("broker down");
        assertThat(afterFailure.getPublishedAt()).isNull();

        // 백오프 중에는 조회 대상이 아니므로 바로 다시 돌려도 발행을 시도하지 않는다.
        assertThat(relay.relayPending()).isZero();
        verify(publisher, times(1)).publish(any());

        makeDue(saved.getId());
        doNothing().when(publisher).publish(any());

        assertThat(relay.relayPending()).isEqualTo(1);

        NotificationOutbox published = repository.findById(saved.getId()).orElseThrow();
        assertThat(published.getStatus()).isEqualTo(NotificationOutboxStatus.PUBLISHED);
        assertThat(published.getAttemptCount()).isEqualTo(2);
        assertThat(published.getPublishedAt()).isNotNull();
        assertThat(published.getLastError()).isNull();
        ArgumentCaptor<ReservationNotificationMessage> sent = ArgumentCaptor.forClass(ReservationNotificationMessage.class);
        verify(publisher, times(2)).publish(sent.capture());
        assertThat(sent.getValue().eventId()).isEqualTo(saved.getEventId());
        assertThat(sent.getValue().reservationId()).isEqualTo(41L);
        assertThat(sent.getValue().userId()).isEqualTo(8911L);
    }

    @Test
    void 최대_시도_횟수만큼_실패하면_FAILED로_두고_ERROR_로그를_남기며_더_시도하지_않는다() {
        NotificationOutbox saved = pending(41L);
        doThrow(new NotificationPublishException("broker down", NotificationPublishFailure.PERMANENT)).when(publisher).publish(any());

        try (LogEventCapture logs = LogEventCapture.of(NotificationOutboxRecorder.class)) {
            for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
                relay.relayPending();
                makeDue(saved.getId());
            }

            NotificationOutbox failed = repository.findById(saved.getId()).orElseThrow();
            assertThat(failed.getStatus()).isEqualTo(NotificationOutboxStatus.FAILED);
            assertThat(failed.getAttemptCount()).isEqualTo(properties.maxAttempts());
            assertThat(failed.getLastError()).contains("broker down");
            assertThat(logs.eventsNamed("notification_outbox_retry_scheduled")).hasSize(properties.maxAttempts() - 1);
            assertThat(logs.eventsNamed("notification_outbox_failed")).hasSize(1);
            ILoggingEvent error = logs.eventsNamed("notification_outbox_failed").getFirst();
            assertThat(error.getLevel().toString()).isEqualTo("ERROR");
            assertThat(keyValue(error, "eventId")).isEqualTo(saved.getEventId());
            assertThat(keyValue(error, "attempts")).isEqualTo(properties.maxAttempts());
        }

        // FAILED 행은 조회 대상이 아니다.
        relay.relayPending();
        verify(publisher, times(properties.maxAttempts())).publish(any());
    }

    @Test
    void 한_행이_실패하면_이번_주기의_나머지는_미루고_다음_주기에_백오프_중인_행을_건너뛰고_발행한다() {
        NotificationOutbox first = pending(41L);
        NotificationOutbox second = pending(42L);
        doThrow(new NotificationPublishException("broker down", NotificationPublishFailure.PERMANENT)).doNothing().when(publisher).publish(any());

        assertThat(relay.relayPending()).isZero();

        verify(publisher, times(1)).publish(any());
        assertThat(repository.findById(second.getId()).orElseThrow().getAttemptCount()).isZero();

        assertThat(relay.relayPending()).isEqualTo(1);

        assertThat(repository.findById(first.getId()).orElseThrow().getStatus()).isEqualTo(NotificationOutboxStatus.PENDING);
        assertThat(repository.findById(second.getId()).orElseThrow().getStatus()).isEqualTo(NotificationOutboxStatus.PUBLISHED);
    }

    @Test
    void 대기_행은_id_순서로_발행한다() {
        pending(41L);
        pending(42L);
        pending(43L);

        assertThat(relay.relayPending()).isEqualTo(3);

        InOrder order = inOrder(publisher);
        for (long reservationId = 41L; reservationId <= 43L; reservationId++) {
            long expected = reservationId;
            order.verify(publisher).publish(org.mockito.ArgumentMatchers.argThat(
                    message -> message.reservationId() == expected));
        }
    }

    @Test
    void payload를_읽을_수_없는_행은_발행_실패로_기록하고_발행자를_부르지_않는다() {
        NotificationOutbox broken = repository.save(NotificationOutbox.pending(UUID.randomUUID().toString(),
                NotificationOutboxEventType.RESERVATION_CONFIRMED, 41L, "{not json", Instant.now()));

        assertThat(relay.relayPending()).isZero();

        verify(publisher, never()).publish(any());
        NotificationOutbox row = repository.findById(broken.getId()).orElseThrow();
        assertThat(row.getStatus()).isEqualTo(NotificationOutboxStatus.PENDING);
        assertThat(row.getAttemptCount()).isEqualTo(1);
        assertThat(row.getLastError()).isNotBlank();
    }

    private NotificationOutbox pending(long reservationId) {
        ReservationNotificationMessage message = ReservationNotificationMessage.builder()
                .eventId(UUID.randomUUID().toString()).reservationId(reservationId).userId(8911L)
                .confirmedAt(Instant.parse("2026-12-02T01:02:03Z")).build();
        String payload = "{\"eventId\":\"%s\",\"reservationId\":%d,\"userId\":8911,\"confirmedAt\":\"2026-12-02T01:02:03Z\"}"
                .formatted(message.eventId(), reservationId);
        return repository.save(NotificationOutbox.pending(message.eventId(),
                NotificationOutboxEventType.RESERVATION_CONFIRMED, reservationId, payload, Instant.now()));
    }

    /** 백오프를 기다리지 않고 바로 다시 조회되도록 다음 시도 시각을 과거로 돌린다. */
    private void makeDue(Long outboxId) {
        jdbc.update("UPDATE notification_outbox SET next_attempt_at = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.now().minus(Duration.ofSeconds(1))), outboxId);
    }
}
