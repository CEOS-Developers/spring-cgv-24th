package com.ceos.cgv.domain.notification.outbox;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationOutboxTest {
    private static final Instant NOW = Instant.parse("2026-12-02T01:02:03Z");

    private static NotificationOutbox pending() {
        return NotificationOutbox.pending("event-1", NotificationOutboxEventType.RESERVATION_CONFIRMED, 41L, "{}", NOW);
    }

    @Test
    void 새_이벤트는_시도_없이_PENDING으로_시작하고_바로_발행_대상이_된다() {
        NotificationOutbox outbox = pending();

        assertThat(outbox.getStatus()).isEqualTo(NotificationOutboxStatus.PENDING);
        assertThat(outbox.getAttemptCount()).isZero();
        assertThat(outbox.getNextAttemptAt()).isEqualTo(NOW);
        assertThat(outbox.getPublishedAt()).isNull();
    }

    @Test
    void 필수_값이_없으면_만들_수_없다() {
        assertThatThrownBy(() -> NotificationOutbox.pending(" ", NotificationOutboxEventType.RESERVATION_CONFIRMED, 41L, "{}", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotificationOutbox.pending("event-1", null, 41L, "{}", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotificationOutbox.pending("event-1", NotificationOutboxEventType.RESERVATION_CONFIRMED, null, "{}", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotificationOutbox.pending("event-1", NotificationOutboxEventType.RESERVATION_CONFIRMED, 41L, "", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotificationOutbox.pending("event-1", NotificationOutboxEventType.RESERVATION_CONFIRMED, 41L, "{}", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 실패는_시도_횟수를_세고_다음_시도_시각을_옮기며_오류는_500자로_자른다() {
        NotificationOutbox outbox = pending();
        Instant later = NOW.plusSeconds(4);

        outbox.retryLater("x".repeat(800), later);

        assertThat(outbox.getStatus()).isEqualTo(NotificationOutboxStatus.PENDING);
        assertThat(outbox.getAttemptCount()).isEqualTo(1);
        assertThat(outbox.getNextAttemptAt()).isEqualTo(later);
        assertThat(outbox.getLastError()).hasSize(500);
    }

    @Test
    void 성공하면_PUBLISHED로_바뀌고_이전_오류를_지운다() {
        NotificationOutbox outbox = pending();
        outbox.retryLater("broker down", NOW.plusSeconds(1));

        outbox.markPublished(NOW.plusSeconds(2));

        assertThat(outbox.getStatus()).isEqualTo(NotificationOutboxStatus.PUBLISHED);
        assertThat(outbox.getAttemptCount()).isEqualTo(2);
        assertThat(outbox.getPublishedAt()).isEqualTo(NOW.plusSeconds(2));
        assertThat(outbox.getLastError()).isNull();
    }

    @Test
    void 포기하면_FAILED가_되고_끝난_행은_더_바꿀_수_없다() {
        NotificationOutbox outbox = pending();

        outbox.giveUp("broker down");

        assertThat(outbox.getStatus()).isEqualTo(NotificationOutboxStatus.FAILED);
        assertThat(outbox.getAttemptCount()).isEqualTo(1);
        assertThatThrownBy(() -> outbox.markPublished(NOW)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> outbox.retryLater("again", NOW)).isInstanceOf(IllegalStateException.class);
    }
}
