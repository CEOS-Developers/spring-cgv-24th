package com.ceos24.cgv.domain.notification.event;

/** 다른 스레드에서 지연 로딩이 일어나지 않도록 엔티티 대신 필요한 값만 담는다. */
public record PaymentCompletedEvent(Long paymentId, Long memberId, String email, Long amount) {}
