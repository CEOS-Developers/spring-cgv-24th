package com.ceos24.cgv.domain.reservation.dto;

// 커밋 후 스프링 이벤트이자 브로커 메시지 본문. 내용은 알림 행에 있어 id만 넘긴다.
// 같은 알림을 여러 번 보내도(즉시 발행 + 릴레이, 브로커 재배달) id가 같아 소비자가 한 번만 처리한다.
public record ReservationTicketMessage(Long notificationId) {
}
