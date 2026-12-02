package com.ceos24.cgv.domain.reservation.controller;

import com.ceos24.cgv.domain.reservation.dto.ReservationTicketConsumerStatus;
import com.ceos24.cgv.domain.reservation.service.ReservationTicketConsumerAdminService;
import com.ceos24.cgv.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 권한 검사는 SecurityConfig의 /api/admin/** 규칙이 한다. 브로커가 없는 운영에는 이 API가 없다.
@Tag(name = "예매 알림 관리", description = "관리자 전용 티켓 알림 소비자 제어")
@RestController
@RequestMapping("/api/admin/reservations/ticket-consumer")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.transport", havingValue = "rabbitmq", matchIfMissing = true)
public class ReservationTicketConsumerAdminController {

    private final ReservationTicketConsumerAdminService consumerAdminService;

    @Operation(summary = "티켓 알림 소비자 상태 — 실행 여부, 대기 메시지 수, DLQ 메시지 수")
    @GetMapping
    public ApiResponse<ReservationTicketConsumerStatus> status() {
        return ApiResponse.success(consumerAdminService.status());
    }

    @Operation(summary = "티켓 알림 소비 중지 — 발행은 계속되고 메시지는 큐에 쌓인다")
    @PostMapping("/stop")
    public ApiResponse<ReservationTicketConsumerStatus> stop() {
        return ApiResponse.success(consumerAdminService.stop());
    }

    @Operation(summary = "티켓 알림 소비 재시작 — 쌓인 메시지부터 처리한다")
    @PostMapping("/start")
    public ApiResponse<ReservationTicketConsumerStatus> start() {
        return ApiResponse.success(consumerAdminService.start());
    }
}
