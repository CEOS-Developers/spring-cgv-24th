package com.ceos24.cgv.domain.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AsyncNotificationWorker {
    private final NotificationWriter writer;

    @Async("notificationExecutor")
    public void deliver(NotificationEvent event) {
        long started = System.nanoTime();
        try {
            writer.write(event);
            log.info("notification completed eventId={} elapsedMs={}", event.eventId(),
                    (System.nanoTime() - started) / 1_000_000);
        } catch (Exception e) {
            log.error("notification failed eventId={}", event.eventId(), e);
            throw e;
        }
    }
}
