package com.ceos24.cgv.domain.notification.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 결제 알림의 처리 결과. paymentId 유니크 제약으로 결제당 한 건만 남긴다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class NotificationHistory {

    public enum Status {
        SENT,
        FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long paymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public NotificationHistory(Long paymentId, Status status) {
        this.paymentId = paymentId;
        changeStatus(status);
    }

    public void changeStatus(Status status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }
}
