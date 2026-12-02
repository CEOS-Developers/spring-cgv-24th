package com.ceos.cgv.domain.notification.outbox;

import com.ceos.cgv.domain.notification.messaging.ReservationNotificationConsumer;
import com.ceos.cgv.domain.notification.outbox.relay.NotificationOutboxRelay;
import com.ceos.cgv.domain.notification.outbox.relay.NotificationOutboxRelayScheduler;
import com.ceos.cgv.domain.notification.support.BrokerlessRabbitmqModeFixture;
import com.ceos.cgv.domain.reservation.event.ReservationConfirmedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 이벤트 저장이 업무 트랜잭션과 함께 커밋되거나 함께 롤백되는지 확인한다. */
class NotificationOutboxWriterIntegrationTest extends BrokerlessRabbitmqModeFixture {
    private static final ReservationConfirmedEvent EVENT =
            new ReservationConfirmedEvent(41L, 8911L, Instant.parse("2026-12-02T01:02:03Z"));

    @Autowired ApplicationEventPublisher events;
    @Autowired PlatformTransactionManager transactionManager;

    @Autowired ApplicationContext context;

    @Test
    void relay_enabled_를_끄면_스케줄러만_빠지고_consumer_enabled_를_끄면_컨슈머가_빠진다() {
        assertThat(context.getBeanNamesForType(NotificationOutboxRelayScheduler.class)).isEmpty();
        assertThat(context.getBeanNamesForType(NotificationOutboxRelay.class)).hasSize(1);
        assertThat(context.getBeanNamesForType(NotificationOutboxWriter.class)).hasSize(1);
        assertThat(context.getBeanNamesForType(ReservationNotificationConsumer.class)).isEmpty();
    }

    @Test
    void 트랜잭션이_커밋되면_outbox에_PENDING_한_행이_남는다() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> events.publishEvent(EVENT));

        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM notification_outbox");
        assertThat(row.get("STATUS")).isEqualTo("PENDING");
        assertThat(row.get("EVENT_TYPE")).isEqualTo("RESERVATION_CONFIRMED");
        assertThat(((Number) row.get("RESERVATION_ID")).longValue()).isEqualTo(41L);
        assertThat(((Number) row.get("ATTEMPT_COUNT")).intValue()).isZero();
        assertThat(row.get("PUBLISHED_AT")).isNull();
        assertThat(row.get("NEXT_ATTEMPT_AT")).isNotNull();
        assertThat(row.get("CREATED_AT")).isNotNull();
        assertThat((String) row.get("PAYLOAD"))
                .contains("\"eventId\":\"" + row.get("EVENT_ID") + "\"")
                .contains("\"reservationId\":41")
                .contains("\"userId\":8911");
    }

    @Test
    void 트랜잭션이_롤백되면_outbox_행도_함께_사라진다() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            events.publishEvent(EVENT);
            status.setRollbackOnly();
        });

        assertThat(count("notification_outbox")).isZero();
    }

    @Test
    void 트랜잭션_밖에서_발행하면_조용히_유실하지_않고_예외를_던진다() {
        assertThatThrownBy(() -> events.publishEvent(EVENT)).isInstanceOf(IllegalTransactionStateException.class);

        assertThat(count("notification_outbox")).isZero();
    }
}
