package com.ceos24.springboot.notification.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "payment_notification")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentNotification {

    @Id
    @Column(name = "payment_id")
    private Long paymentId;

    @Column(nullable = false, length = 255)
    private String message;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public PaymentNotification(Long paymentId, String message) {
        this.paymentId = paymentId;
        this.message = message;
        this.createdAt = LocalDateTime.now();
    }
}