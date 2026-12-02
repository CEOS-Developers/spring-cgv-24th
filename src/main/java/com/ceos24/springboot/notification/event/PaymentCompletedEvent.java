package com.ceos24.springboot.notification.event;

public record PaymentCompletedEvent(
        Long paymentId
) {
}