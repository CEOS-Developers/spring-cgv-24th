package com.ceos24.cgv.domain.reservation.dto;

import com.ceos24.cgv.domain.reservation.entity.Reservation;
import com.ceos24.cgv.domain.reservation.entity.ReservationSeat;
import com.ceos24.cgv.domain.screening.entity.Screening;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

// 알림에 필요한 값을 확정 트랜잭션 안에서 미리 담는다. 알림 스레드가 DB를 다시 읽으면
// 알림 API를 기다리는 동안 커넥션을 쥐게 된다.
public record ReservationConfirmedEvent(
        Long reservationId,
        Long userId,
        String movieTitle,
        String branchName,
        String theaterName,
        LocalDateTime startAt,
        List<String> seatLabels
) {
    public static ReservationConfirmedEvent from(Reservation reservation) {
        Screening screening = reservation.getScreening();
        return new ReservationConfirmedEvent(
                reservation.getId(),
                reservation.getUser().getId(),
                screening.getMovie().getTitle(),
                screening.getTheater().getBranch().getName(),
                screening.getTheater().getName(),
                screening.getStartAt(),
                reservation.getSeats().stream()
                        .filter(ReservationSeat::isOccupied)
                        .sorted(Comparator.comparingInt(ReservationSeat::getRowNum)
                                .thenComparingInt(ReservationSeat::getColNum))
                        .map(ReservationSeat::getLabel)
                        .toList()
        );
    }

    public String ticketMessage() {
        return "[CGV] %s %s %s %s 좌석 %s".formatted(
                movieTitle, branchName, theaterName, startAt, String.join(",", seatLabels));
    }
}
