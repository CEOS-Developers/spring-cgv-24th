package com.ceos24.cgv.domain.reservation.dto;

/**
 * @param readyMessages        소비자에게 아직 넘기지 않은 메시지 수. 소비자가 가져가 처리 중인(ack 전) 메시지는 빠진다.
 * @param deadLetterMessages   재시도를 다 써도 실패해 DLQ에 쌓인 메시지 수
 * @param pendingNotifications 확정됐지만 아직 브로커에 넘기지 못한 알림 수(아웃박스). 릴레이가 다시 발행한다
 * @param failedNotifications  마지막 발송 시도가 실패한 알림 수. last_error에 원인이 있다
 */
public record ReservationTicketConsumerStatus(
        boolean running,
        long readyMessages,
        long deadLetterMessages,
        long pendingNotifications,
        long failedNotifications
) {
}
