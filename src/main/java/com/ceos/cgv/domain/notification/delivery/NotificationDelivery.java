package com.ceos.cgv.domain.notification.delivery;

import com.ceos.cgv.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 이미 발송한 알림의 처리 이력. event_id 의 유니크 제약이 같은 이벤트를 두 번 기록하지 못하게 막는다.
 * 같은 메시지가 다시 전달되면 이 행을 보고 발송을 건너뛴다.
 */
@Entity
@Table(
        name = "notification_delivery",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_delivery_event_id", columnNames = "event_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationDelivery extends BaseTimeEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36)
    private String eventId;

    @Column(name = "reservation_id", nullable = false)
    private Long reservationId;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    @Builder
    private NotificationDelivery(String eventId, Long reservationId, Instant sentAt) {
        if (eventId == null || eventId.isBlank() || reservationId == null || sentAt == null) {
            throw new IllegalArgumentException("Delivery history needs eventId, reservationId and sentAt");
        }
        this.eventId = eventId;
        this.reservationId = reservationId;
        this.sentAt = sentAt;
    }

    /** 발송을 마친 이벤트의 처리 이력. */
    public static NotificationDelivery sent(String eventId, Long reservationId, Instant sentAt) {
        return builder().eventId(eventId).reservationId(reservationId).sentAt(sentAt).build();
    }
}
