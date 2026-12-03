package com.ceos24.cgv.domain.notification.entity;

import com.ceos24.cgv.domain.notification.event.PaymentCompletedEvent;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 결제와 같은 트랜잭션에 저장하는 "보내야 할 알림". Redis에 발행되기 전까지 PENDING이다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "outbox_event", indexes = @Index(name = "idx_outbox_status_id", columnList = "status, id"))
public class OutboxEvent {

    public enum Status {
        PENDING,
        PUBLISHED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long paymentId;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private Long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime publishedAt;

    public OutboxEvent(Long paymentId, Long memberId, String email, Long amount) {
        this.paymentId = paymentId;
        this.memberId = memberId;
        this.email = email;
        this.amount = amount;
        this.status = Status.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public void markPublished() {
        this.status = Status.PUBLISHED;
        this.publishedAt = LocalDateTime.now();
    }

    public PaymentCompletedEvent toMessage() {
        return new PaymentCompletedEvent(paymentId, memberId, email, amount);
    }
}
