package com.ceos24.cgv.domain.reservation.entity;

// PENDING: 확정과 함께 저장됨, 아직 브로커에 넘기지 않음(아웃박스). 릴레이가 다시 발행하는 대상이다.
// PUBLISHED: 브로커가 받음. SENDING: 소비자 하나가 선점해 보내는 중. SENT: 보냄. 이 상태의 메시지가 다시 오면 건너뛴다.
// FAILED: 마지막 시도가 실패함. 재시도가 남았으면 다시 선점할 수 있고, 다 썼으면 DLQ에 메시지가 있다.
public enum TicketNotificationStatus {
    PENDING,
    PUBLISHED,
    SENDING,
    SENT,
    FAILED
}
