package com.ceos24.spring_cgv.domain.reservation.event;

public record OrderEvent(
        String orderId,
        Long memberId
) {}
