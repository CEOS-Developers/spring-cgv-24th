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
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static com.ceos.cgv.support.LogEventCapture.keyValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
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
    @Autowired NotificationOutboxRecorder recorder;
    @Autowired ObjectMapper mapper;

    @Test
    void 발행이_실패하면_PENDING으로_남아_백오프_뒤에_다시_시도하고_성공하면_PUBLISHED가_된다() {
        NotificationOutbox saved = pending(41L);
        doThrow(brokerDown()).when(publisher).publish(any());
        Instant beforeFirstTry = Instant.now();

        assertThat(relay.relayPending()).isZero();

        NotificationOutbox afterFailure = repository.findById(saved.getId()).orElseThrow();
        assertThat(afterFailure.getStatus()).isEqualTo(NotificationOutboxStatus.PENDING);
        assertThat(afterFailure.getAttemptCount()).isEqualTo(1);
        assertThat(afterFailure.getNextAttemptAt()).isAfterOrEqualTo(beforeFirstTry.plus(properties.initialBackoff()));
        assertThat(afterFailure.getLastError()).contains("BROKER_UNAVAILABLE").contains("NotificationPublishException")
                .contains("broker down");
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
    void 영구_실패가_최대_시도_횟수만큼_이어지면_FAILED로_두고_ERROR_로그를_남기며_더_시도하지_않는다() {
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
            assertThat(keyValue(error, "failure")).isEqualTo(NotificationPublishFailure.PERMANENT);
            assertThat(keyValue(logs.eventsNamed("notification_outbox_retry_scheduled").getFirst(), "failure"))
                    .isEqualTo(NotificationPublishFailure.PERMANENT);
        }

        // FAILED 행은 조회 대상이 아니다.
        relay.relayPending();
        verify(publisher, times(properties.maxAttempts())).publish(any());
    }

    @Test
    void 한_행이_실패하면_이번_주기의_나머지는_미루고_다음_주기에_백오프_중인_행을_건너뛰고_발행한다() {
        NotificationOutbox first = pending(41L);
        NotificationOutbox second = pending(42L);
        doThrow(brokerDown()).doNothing().when(publisher).publish(any());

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
    void payload를_읽을_수_없는_행은_영구_실패로_기록하고_발행자를_부르지_않으며_최대_시도_횟수에_FAILED가_된다() {
        NotificationOutbox broken = repository.save(NotificationOutbox.pending(UUID.randomUUID().toString(),
                NotificationOutboxEventType.RESERVATION_CONFIRMED, 41L, "{not json", Instant.now()));

        try (LogEventCapture logs = LogEventCapture.of(NotificationOutboxRecorder.class)) {
            assertThat(relay.relayPending()).isZero();

            NotificationOutbox row = repository.findById(broken.getId()).orElseThrow();
            assertThat(row.getStatus()).isEqualTo(NotificationOutboxStatus.PENDING);
            assertThat(row.getAttemptCount()).isEqualTo(1);
            assertThat(row.getLastError()).startsWith("PERMANENT").contains("could not be read");
            assertThat(keyValue(logs.eventsNamed("notification_outbox_retry_scheduled").getFirst(), "failure"))
                    .isEqualTo(NotificationPublishFailure.PERMANENT);

            for (int attempt = 2; attempt <= properties.maxAttempts(); attempt++) {
                makeDue(broken.getId());
                relay.relayPending();
            }

            assertThat(repository.findById(broken.getId()).orElseThrow().getStatus())
                    .isEqualTo(NotificationOutboxStatus.FAILED);
            assertThat(logs.eventsNamed("notification_outbox_failed")).hasSize(1);
        }
        verify(publisher, never()).publish(any());
    }

    @Test
    void 브로커_불가_실패는_최대_시도_횟수를_넘겨도_FAILED로_만들지_않고_상한_있는_백오프로_계속_시도한다() {
        NotificationOutbox saved = pending(41L);
        doThrow(brokerDown()).when(publisher).publish(any());
        int outageAttempts = properties.maxAttempts() * 3;

        try (LogEventCapture logs = LogEventCapture.of(NotificationOutboxRecorder.class)) {
            for (int attempt = 1; attempt <= outageAttempts; attempt++) {
                Instant before = Instant.now();
                relay.relayPending();

                NotificationOutbox row = repository.findById(saved.getId()).orElseThrow();
                assertThat(row.getStatus()).as("attempt %d", attempt).isEqualTo(NotificationOutboxStatus.PENDING);
                assertThat(row.getAttemptCount()).as("모든 시도를 센다").isEqualTo(attempt);
                assertThat(Duration.between(before, row.getNextAttemptAt()))
                        .as("백오프는 상한을 넘지 않는다").isLessThanOrEqualTo(properties.maxBackoff().plusSeconds(1));
                makeDue(saved.getId());
            }

            assertThat(logs.eventsNamed("notification_outbox_failed")).isEmpty();
            assertThat(logs.eventsNamed("notification_outbox_retry_scheduled")).hasSize(outageAttempts);
            assertThat(keyValue(logs.eventsNamed("notification_outbox_retry_scheduled").getFirst(), "failure"))
                    .isEqualTo(NotificationPublishFailure.BROKER_UNAVAILABLE);
        }
        // 상한에 이른 백오프를 직접 확인한다. 마지막 실패 뒤 다음 시도 시각이 상한 근처로 멀어져 있어야 한다.
        relay.relayPending();
        NotificationOutbox capped = repository.findById(saved.getId()).orElseThrow();
        assertThat(Duration.between(Instant.now(), capped.getNextAttemptAt()))
                .isBetween(properties.maxBackoff().minusSeconds(2), properties.maxBackoff().plusSeconds(1));

        // 브로커가 돌아오면 같은 행이 그대로 나간다.
        doNothing().when(publisher).publish(any());
        makeDue(saved.getId());

        assertThat(relay.relayPending()).isEqualTo(1);

        NotificationOutbox published = repository.findById(saved.getId()).orElseThrow();
        assertThat(published.getStatus()).isEqualTo(NotificationOutboxStatus.PUBLISHED);
        assertThat(published.getAttemptCount()).isEqualTo(outageAttempts + 2);
    }

    @Test
    void 분류하지_못한_예외는_영구_실패로_보고_최대_시도_횟수에_FAILED가_된다() {
        NotificationOutbox saved = pending(41L);
        doThrow(new IllegalStateException("unexpected")).when(publisher).publish(any());

        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            relay.relayPending();
            makeDue(saved.getId());
        }

        NotificationOutbox failed = repository.findById(saved.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(NotificationOutboxStatus.FAILED);
        assertThat(failed.getLastError()).startsWith("PERMANENT").contains("IllegalStateException");
    }

    @Test
    void 영구_실패는_브로커_불가로_쌓인_시도_횟수_위에서도_최대_시도_횟수에_이르렀으면_바로_FAILED가_된다() {
        NotificationOutbox saved = pending(41L);
        doThrow(brokerDown()).when(publisher).publish(any());
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            relay.relayPending();
            makeDue(saved.getId());
        }
        assertThat(repository.findById(saved.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationOutboxStatus.PENDING);

        doThrow(new NotificationPublishException("broker rejected", NotificationPublishFailure.PERMANENT))
                .when(publisher).publish(any());
        relay.relayPending();

        NotificationOutbox failed = repository.findById(saved.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(NotificationOutboxStatus.FAILED);
        assertThat(failed.getAttemptCount()).isEqualTo(properties.maxAttempts() + 1);
    }

    @Test
    void 한_주기의_처리_시간이_상한을_넘으면_행_사이에서_멈추고_남은_행은_다음_주기에_나간다() {
        NotificationOutbox first = pending(41L);
        NotificationOutbox second = pending(42L);
        NotificationOutbox third = pending(43L);
        AdvancingClock clock = new AdvancingClock();
        // 발행 한 번이 6초 걸린다고 가정한다. 상한은 10초이므로 두 번째 발행 뒤(12초)에 멈춘다.
        doAnswer(invocation -> {
            clock.advance(Duration.ofSeconds(6));
            return null;
        }).when(publisher).publish(any());
        NotificationOutboxRelay budgeted = relayWith(clock, Duration.ofSeconds(10));

        try (LogEventCapture logs = LogEventCapture.of(NotificationOutboxRelay.class)) {
            assertThat(budgeted.relayPending()).isEqualTo(2);

            assertThat(statusOf(first)).isEqualTo(NotificationOutboxStatus.PUBLISHED);
            assertThat(statusOf(second)).isEqualTo(NotificationOutboxStatus.PUBLISHED);
            assertThat(statusOf(third)).isEqualTo(NotificationOutboxStatus.PENDING);
            assertThat(repository.findById(third.getId()).orElseThrow().getAttemptCount()).isZero();
            verify(publisher, times(2)).publish(any());
            assertThat(logs.eventsNamed("notification_outbox_relay_budget_exceeded")).hasSize(1);
            ILoggingEvent exceeded = logs.eventsNamed("notification_outbox_relay_budget_exceeded").getFirst();
            assertThat(keyValue(exceeded, "published")).isEqualTo(2);
            assertThat(keyValue(exceeded, "remaining")).isEqualTo(1);
        }

        assertThat(budgeted.relayPending()).isEqualTo(1);
        assertThat(statusOf(third)).isEqualTo(NotificationOutboxStatus.PUBLISHED);
    }

    @Test
    void 상한이_아주_짧아도_한_주기에_첫_행은_반드시_발행한다() {
        NotificationOutbox first = pending(41L);
        NotificationOutbox second = pending(42L);
        AdvancingClock clock = new AdvancingClock();
        doAnswer(invocation -> {
            clock.advance(Duration.ofSeconds(5));
            return null;
        }).when(publisher).publish(any());
        NotificationOutboxRelay budgeted = relayWith(clock, Duration.ofMillis(1));

        assertThat(budgeted.relayPending()).isEqualTo(1);

        assertThat(statusOf(first)).isEqualTo(NotificationOutboxStatus.PUBLISHED);
        assertThat(statusOf(second)).isEqualTo(NotificationOutboxStatus.PENDING);
    }

    @Test
    void 상한_안에서_끝나는_주기는_모든_행을_발행한다() {
        pending(41L);
        pending(42L);
        pending(43L);
        AdvancingClock clock = new AdvancingClock();
        doAnswer(invocation -> {
            clock.advance(Duration.ofSeconds(1));
            return null;
        }).when(publisher).publish(any());

        assertThat(relayWith(clock, Duration.ofSeconds(10)).relayPending()).isEqualTo(3);
    }

    private NotificationOutboxRelay relayWith(Clock clock, Duration relayMaxDuration) {
        NotificationOutboxProperties budget = new NotificationOutboxProperties(properties.batchSize(),
                properties.maxAttempts(), properties.initialBackoff(), properties.maxBackoff(), relayMaxDuration);
        return new NotificationOutboxRelay(repository, recorder, publisher, budget, mapper, clock);
    }

    private NotificationOutboxStatus statusOf(NotificationOutbox row) {
        return repository.findById(row.getId()).orElseThrow().getStatus();
    }

    private static NotificationPublishException brokerDown() {
        return new NotificationPublishException("broker down", NotificationPublishFailure.BROKER_UNAVAILABLE);
    }

    /** 발행 목이 원하는 만큼 시간을 흘려 보낼 수 있는 시계. 처리 시간 상한을 잠자기 없이 확인하려고 쓴다. */
    private static final class AdvancingClock extends Clock {
        private Instant now = Instant.now();

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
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
