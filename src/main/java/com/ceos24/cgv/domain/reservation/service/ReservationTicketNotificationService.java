package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationTicketDelivery;
import com.ceos24.cgv.domain.reservation.entity.ReservationTicketNotification;
import com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus;
import com.ceos24.cgv.domain.reservation.repository.ReservationTicketNotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// 알림 행의 상태 전이를 각각 짧은 트랜잭션으로 둔다. 발송(외부 호출)은 이 트랜잭션들 사이, 밖에서 한다.
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationTicketNotificationService {

    private final ReservationTicketNotificationRepository notificationRepository;
    private final Clock clock;

    // 비어 있으면 이 메시지는 보내지 않는다. 이미 보냈거나, 다른 소비자가 같은 알림을 보내는 중이다.
    @Transactional
    public Optional<ReservationTicketDelivery> claim(Long notificationId) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (notificationRepository.claim(notificationId, now, now.minus(ReservationTicketNotification.CLAIM_LEASE)) == 0) {
            return Optional.empty();
        }
        return notificationRepository.findWithUserById(notificationId).map(ReservationTicketDelivery::from);
    }

    @Transactional
    public void markPublished(Long notificationId) {
        notificationRepository.markPublished(notificationId, LocalDateTime.now(clock));
    }

    @Transactional
    public void markSent(Long notificationId) {
        notificationRepository.markSent(notificationId, LocalDateTime.now(clock));
    }

    @Transactional
    public void markFailed(Long notificationId, RuntimeException cause) {
        notificationRepository.markFailed(notificationId,
                ReservationTicketNotification.truncateError(cause.getClass().getSimpleName() + ": " + cause.getMessage()));
    }

    public List<Long> findRelayTargetIds(LocalDateTime pendingBefore) {
        return notificationRepository.findRelayTargetIds(pendingBefore,
                LocalDateTime.now(clock).minus(ReservationTicketNotification.CLAIM_LEASE));
    }

    public long countByStatus(TicketNotificationStatus status) {
        return notificationRepository.countByStatus(status);
    }
}
