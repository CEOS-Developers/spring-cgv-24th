package com.ceos.cgv.domain.notification.sender;

/** 외부 알림 API 호출을 감싼 경계. 실제 제공자는 없고 시뮬레이션 구현만 있다. */
public interface NotificationSender {
    void send(ReservationConfirmedNotification notification);
}
