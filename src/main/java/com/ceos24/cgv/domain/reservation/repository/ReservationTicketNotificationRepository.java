package com.ceos24.cgv.domain.reservation.repository;

import com.ceos24.cgv.domain.reservation.entity.ReservationTicketNotification;
import com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReservationTicketNotificationRepository extends JpaRepository<ReservationTicketNotification, Long> {

    // 같은 알림을 두 소비자가 동시에 받아도 DB가 한 쪽에만 1을 돌려준다. 0이면 이미 보냈거나 다른 소비자가 보내는 중이다.
    // 선점 만료된 SENDING도 가져간다. 선점한 소비자가 보내다 죽은 경우다.
    @Modifying(clearAutomatically = true)
    @Query("""
            update ReservationTicketNotification n
               set n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.SENDING,
                   n.claimedAt = :now, n.attempts = n.attempts + 1
             where n.id = :id
               and (n.status in (com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.PENDING,
                                 com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.PUBLISHED,
                                 com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.FAILED)
                    or (n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.SENDING
                        and n.claimedAt < :leaseExpiredBefore))
            """)
    int claim(@Param("id") Long id, @Param("now") LocalDateTime now,
              @Param("leaseExpiredBefore") LocalDateTime leaseExpiredBefore);

    // 소비자가 발행 확인보다 먼저 선점했으면 그대로 둔다. PENDING일 때만 바꾼다.
    @Modifying(clearAutomatically = true)
    @Query("""
            update ReservationTicketNotification n
               set n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.PUBLISHED, n.publishedAt = :now
             where n.id = :id and n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.PENDING
            """)
    int markPublished(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true)
    @Query("""
            update ReservationTicketNotification n
               set n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.SENT,
                   n.sentAt = :now, n.lastError = null
             where n.id = :id and n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.SENDING
            """)
    int markSent(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true)
    @Query("""
            update ReservationTicketNotification n
               set n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.FAILED, n.lastError = :error
             where n.id = :id and n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.SENDING
            """)
    int markFailed(@Param("id") Long id, @Param("error") String error);

    // 발행되지 못한 채 남은 알림(커밋 직후 서버가 죽었거나 브로커가 죽어 있었다)과, 보내다 멈춘 알림.
    @Query("""
            select n.id from ReservationTicketNotification n
             where (n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.PENDING
                    and n.createdAt < :pendingBefore)
                or (n.status = com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus.SENDING
                    and n.claimedAt < :leaseExpiredBefore)
             order by n.id
            """)
    List<Long> findRelayTargetIds(@Param("pendingBefore") LocalDateTime pendingBefore,
                                  @Param("leaseExpiredBefore") LocalDateTime leaseExpiredBefore);

    long countByStatus(TicketNotificationStatus status);

    @Query("select n from ReservationTicketNotification n join fetch n.user where n.id = :id")
    java.util.Optional<ReservationTicketNotification> findWithUserById(@Param("id") Long id);
}
