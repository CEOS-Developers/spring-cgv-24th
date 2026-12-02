package com.ceos24.cgv.domain.reservation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

// 아웃박스 릴레이. 커밋 직후 즉시 발행이 실패했거나(브로커 장애), 발행 전에 서버가 죽었거나, 보내던 소비자가 죽은 알림을 다시 보낸다.
// 즉시 발행과 겹쳐 같은 알림이 두 번 발행될 수 있지만, 소비자의 선점이 한 번만 보내게 한다.
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationTicketRelay {

    // 즉시 발행은 보통 수십 ms 안에 끝난다. 그보다 충분히 오래된 PENDING만 잡아 즉시 발행과 겹치는 일을 줄인다.
    static final Duration PENDING_GRACE = Duration.ofSeconds(10);

    private final ReservationTicketNotificationService notificationService;
    private final ReservationTicketSender ticketSender;
    private final Clock clock;

    @Scheduled(initialDelay = 10, fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    public void relayStale() {
        relayPendingCreatedBefore(LocalDateTime.now(clock).minus(PENDING_GRACE));
    }

    // 한 건이라도 실패하면 이번 회차를 멈춘다. 브로커가 죽어 있으면 나머지도 연결 시간 제한만큼씩 기다리다 실패할 뿐이다.
    // 남은 알림은 PENDING 그대로라 다음 회차에 다시 잡힌다.
    public int relayPendingCreatedBefore(LocalDateTime pendingBefore) {
        List<Long> targets = notificationService.findRelayTargetIds(pendingBefore);
        int relayed = 0;
        for (Long notificationId : targets) {
            try {
                ticketSender.send(notificationId);
                relayed++;
            } catch (RuntimeException e) {
                log.warn("[Relay] 알림 재발행 실패, 다음 회차에 다시 시도 notificationId={} reason={}",
                        notificationId, e.getMessage());
                break;
            }
        }
        if (!targets.isEmpty()) {
            log.info("[Relay] 알림 재발행 {}/{}건", relayed, targets.size());
        }
        return relayed;
    }
}
