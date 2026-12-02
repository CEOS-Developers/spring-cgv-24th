package com.ceos.cgv.domain.notification.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** eventId 가 이력 열 길이(36자)에 맞는 정규 UUID 일 때만 메시지를 만들 수 있는지 확인한다. */
class ReservationNotificationMessageTest {
    private static final Instant CONFIRMED_AT = Instant.parse("2026-12-02T01:02:03Z");

    @Test
    void 정규_UUID_문자열은_받는다() {
        String eventId = UUID.randomUUID().toString();

        assertThat(message(eventId).eventId()).isEqualTo(eventId);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "  ",
            "event-1",
            // 비어 있지 않은 37자: 이전에는 통과해 발송 뒤 이력 저장에서 열 길이를 넘었다.
            "123e4567-e89b-12d3-a456-4266141740000",
            // UUID.fromString 은 받아 주지만 다시 문자열로 만들면 달라지는 짧은 표기
            "1-1-1-1-1",
            // 36자이지만 대문자 표기
            "123E4567-E89B-12D3-A456-426614174000",
            // 36자이지만 16진수가 아니다
            "123e4567-e89b-12d3-a456-42661417400z"
    })
    void 정규_UUID_가_아니면_발송_전에_거절한다(String eventId) {
        assertThatThrownBy(() -> message(eventId)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void eventId_가_없거나_다른_필수_값이_없으면_거절한다() {
        assertThatThrownBy(() -> message(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReservationNotificationMessage.builder().eventId(UUID.randomUUID().toString())
                .reservationId(null).userId(8911L).confirmedAt(CONFIRMED_AT).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static ReservationNotificationMessage message(String eventId) {
        return ReservationNotificationMessage.builder().eventId(eventId).reservationId(41L).userId(8911L)
                .confirmedAt(CONFIRMED_AT).build();
    }
}
