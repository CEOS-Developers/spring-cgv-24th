package com.ceos.cgv.domain.notification.outbox;

import com.ceos.cgv.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 결제 승인 트랜잭션 안에서 업무 데이터와 함께 저장하는 발행 대기 이벤트.
 * 커밋되면 서버가 멈춰도 행이 남아 릴레이가 이어서 발행하고, 롤백되면 이벤트도 함께 사라진다.
 */
@Entity
@Table(
        name = "notification_outbox",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_outbox_event_id", columnNames = "event_id"),
        indexes = @Index(name = "idx_notification_outbox_status_next_attempt", columnList = "status, next_attempt_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationOutbox extends BaseTimeEntity {
    private static final int LAST_ERROR_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private NotificationOutboxEventType eventType;

    @Column(name = "reservation_id", nullable = false)
    private Long reservationId;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private NotificationOutboxStatus status;

    /** 브로커로 발행을 시도한 횟수. 실패의 성격(브로커 불가인지 영구 실패인지)과 상관없이 성공한 시도까지 모두 센다. */
    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "last_error", length = LAST_ERROR_MAX_LENGTH)
    private String lastError;

    @Builder
    private NotificationOutbox(String eventId, NotificationOutboxEventType eventType, Long reservationId,
                               String payload, Instant nextAttemptAt) {
        if (eventId == null || eventId.isBlank() || eventType == null || reservationId == null
                || payload == null || payload.isBlank() || nextAttemptAt == null) {
            throw new IllegalArgumentException("Outbox event needs eventId, eventType, reservationId, payload and nextAttemptAt");
        }
        this.eventId = eventId;
        this.eventType = eventType;
        this.reservationId = reservationId;
        this.payload = payload;
        this.nextAttemptAt = nextAttemptAt;
        status = NotificationOutboxStatus.PENDING;
        attemptCount = 0;
    }

    /** 발행 대기 상태의 새 이벤트. 만들어진 즉시 릴레이가 가져갈 수 있다. */
    public static NotificationOutbox pending(String eventId, NotificationOutboxEventType eventType,
                                             Long reservationId, String payload, Instant now) {
        return builder().eventId(eventId).eventType(eventType).reservationId(reservationId)
                .payload(payload).nextAttemptAt(now).build();
    }

    public void markPublished(Instant now) {
        requirePending();
        attemptCount++;
        status = NotificationOutboxStatus.PUBLISHED;
        publishedAt = now;
        lastError = null;
    }

    /** 이번 시도가 실패했고 nextAttemptAt 이후에 다시 시도한다. */
    public void retryLater(String error, Instant nextAttemptAt) {
        requirePending();
        if (nextAttemptAt == null) {
            throw new IllegalArgumentException("nextAttemptAt is required");
        }
        attemptCount++;
        this.nextAttemptAt = nextAttemptAt;
        lastError = truncate(error);
    }

    /** 이번 시도까지 실패했고 더 시도하지 않는다. 영구 성격의 실패가 최대 시도 횟수에 이르렀을 때 쓴다. */
    public void giveUp(String error) {
        requirePending();
        attemptCount++;
        status = NotificationOutboxStatus.FAILED;
        lastError = truncate(error);
    }

    private void requirePending() {
        if (status != NotificationOutboxStatus.PENDING) {
            throw new IllegalStateException("Only a pending outbox event can change: status=" + status);
        }
    }

    private static String truncate(String error) {
        if (error == null) {
            return null;
        }
        return error.length() <= LAST_ERROR_MAX_LENGTH ? error : error.substring(0, LAST_ERROR_MAX_LENGTH);
    }
}
