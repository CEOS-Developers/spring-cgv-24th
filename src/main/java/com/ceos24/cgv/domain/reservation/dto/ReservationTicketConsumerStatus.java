package com.ceos24.cgv.domain.reservation.dto;

/**
 * @param readyMessages      소비자에게 아직 넘기지 않은 메시지 수. 소비자가 가져가 처리 중인(ack 전) 메시지는 빠진다.
 * @param deadLetterMessages 재시도를 다 써도 실패해 DLQ에 쌓인 메시지 수
 */
public record ReservationTicketConsumerStatus(
        boolean running,
        long readyMessages,
        long deadLetterMessages
) {
}
