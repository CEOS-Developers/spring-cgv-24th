package com.ceos24.cgv.domain.notification;

public record NotificationEvent(String eventId, String orderId) {
    public static NotificationEvent confirmed(String orderId) {
        return new NotificationEvent(orderId + ":CONFIRMED", orderId);
    }
}
