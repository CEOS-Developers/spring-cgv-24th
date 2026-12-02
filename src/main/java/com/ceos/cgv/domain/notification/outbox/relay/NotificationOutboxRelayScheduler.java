package com.ceos.cgv.domain.notification.outbox.relay;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 릴레이를 일정한 간격으로 깨운다. fixedDelay 라서 이전 실행이 끝난 뒤부터 간격을 센다.
 * 테스트가 릴레이를 직접 호출할 수 있도록 cgv.notification.outbox.relay-enabled=false 로 이 스케줄러만 끌 수 있다.
 * 기본 스케줄러 스레드는 하나라서 다른 스케줄 작업과 번갈아 실행된다.
 */
@Component
@ConditionalOnRabbitmqDelivery
@ConditionalOnProperty(prefix = "cgv.notification.outbox", name = "relay-enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class NotificationOutboxRelayScheduler {
    private final NotificationOutboxRelay relay;

    @Scheduled(fixedDelayString = "${cgv.notification.outbox.relay-delay:1s}",
            initialDelayString = "${cgv.notification.outbox.relay-delay:1s}")
    public void relay() {
        relay.relayPending();
    }
}
