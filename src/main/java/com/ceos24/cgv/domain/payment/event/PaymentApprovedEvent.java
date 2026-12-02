package com.ceos24.cgv.domain.payment.event;

import com.ceos24.cgv.domain.payment.entity.Payment;

public record PaymentApprovedEvent(Long paymentId, Long userId, Long reservationId, Long orderId, Integer amount) {

	public static PaymentApprovedEvent from(Payment payment) {
		Long reservationId = (payment.getReservation() != null) ? payment.getReservation().getId() : null;
		Long orderId = (payment.getOrder() != null) ? payment.getOrder().getId() : null;
		return new PaymentApprovedEvent(payment.getId(), payment.getOwnerId(), reservationId, orderId, payment.getAmount());
	}
}
