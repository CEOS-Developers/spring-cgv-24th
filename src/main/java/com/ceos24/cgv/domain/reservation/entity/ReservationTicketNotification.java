package com.ceos24.cgv.domain.reservation.entity;

import com.ceos24.cgv.domain.screening.entity.Screening;
import com.ceos24.cgv.domain.user.entity.User;
import com.ceos24.cgv.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.stream.Collectors;

// 예매 확정 티켓 알림 한 건. 확정과 같은 트랜잭션에서 저장되는 아웃박스 행이자, 소비자가 "이미 보냈는지" 판단하는 기록이다.
// 상태 전이는 조건부 UPDATE(ReservationTicketNotificationRepository)로만 한다. 같은 메시지를 동시에 받은 소비자 둘 중
// 하나만 선점에 성공해야 해서, 읽고 바꾸는 엔티티 메서드로는 막을 수 없다.
@Getter
@Entity
@Table(name = "reservation_ticket_notification",
        uniqueConstraints = @UniqueConstraint(name = "uk_ticket_notification_reservation", columnNames = "reservation_id"),
        indexes = @Index(name = "idx_ticket_notification_status_created", columnList = "status, created_at"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReservationTicketNotification extends BaseTimeEntity {

    // 발송(2초)보다 넉넉하게 둔다. 선점한 소비자가 이 시간 안에 끝내지 못하면 죽은 것으로 보고 다른 시도가 가져간다.
    public static final Duration CLAIM_LEASE = Duration.ofSeconds(30);
    private static final int MAX_ERROR_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reservation_ticket_notification_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 확정 시점의 내용을 남긴다. 소비자가 예매·회차를 다시 조인하지 않고, 나중에 회차가 바뀌어도 보낸 내용이 남는다.
    @Column(nullable = false, length = 500)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketNotificationStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(length = MAX_ERROR_LENGTH)
    private String lastError;

    private LocalDateTime publishedAt;

    private LocalDateTime claimedAt;

    private LocalDateTime sentAt;

    @Builder
    private ReservationTicketNotification(Reservation reservation, User user, String message) {
        this.reservation = reservation;
        this.user = user;
        this.message = message;
        this.status = TicketNotificationStatus.PENDING;
    }

    public static ReservationTicketNotification forConfirmed(Reservation reservation) {
        return ReservationTicketNotification.builder()
                .reservation(reservation)
                .user(reservation.getUser())
                .message(ticketMessage(reservation))
                .build();
    }

    public static String truncateError(String error) {
        if (error == null || error.length() <= MAX_ERROR_LENGTH) {
            return error;
        }
        return error.substring(0, MAX_ERROR_LENGTH);
    }

    private static String ticketMessage(Reservation reservation) {
        Screening screening = reservation.getScreening();
        String seats = reservation.getSeats().stream()
                .filter(ReservationSeat::isOccupied)
                .sorted(Comparator.comparingInt(ReservationSeat::getRowNum).thenComparingInt(ReservationSeat::getColNum))
                .map(ReservationSeat::getLabel)
                .collect(Collectors.joining(","));
        return "[CGV] %s %s %s %s 좌석 %s".formatted(screening.getMovie().getTitle(),
                screening.getTheater().getBranch().getName(), screening.getTheater().getName(),
                screening.getStartAt(), seats);
    }
}
