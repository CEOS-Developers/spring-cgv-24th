package com.ceos24.cgv.domain.notification.stream;

import com.ceos24.cgv.domain.notification.entity.OutboxEvent;
import com.ceos24.cgv.domain.notification.repository.OutboxEventRepository;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * outbox의 PENDING 알림을 Redis Stream으로 옮긴다. 서버 한 대를 전제로 한다.
 * 발행 직후 PUBLISHED로 바꾸기 전에 죽으면 다시 발행되므로, 중복은 Consumer가 걸러야 한다.
 */
@Slf4j
@Component
public class OutboxRelay {

    private final OutboxEventRepository outboxEventRepository;
    private final PaymentNotificationPublisher publisher;
    private final boolean enabled;

    private final ScheduledExecutorService worker =
            Executors.newSingleThreadScheduledExecutor(task -> new Thread(task, "outbox-relay"));

    public OutboxRelay(
            OutboxEventRepository outboxEventRepository,
            PaymentNotificationPublisher publisher,
            @Value("${notification.relay.enabled}") boolean enabled) {
        this.outboxEventRepository = outboxEventRepository;
        this.publisher = publisher;
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (enabled) {
            worker.scheduleWithFixedDelay(this::relaySafely, 0, 1, TimeUnit.SECONDS);
        }
    }

    @PreDestroy
    public void stop() {
        worker.shutdown();
    }

    private void relaySafely() {
        try {
            relay();
        } catch (Exception e) {
            // 예외가 밖으로 나가면 반복 실행이 멈춘다. 남은 PENDING은 다음 주기에 다시 시도한다
            log.error("outbox_relay_failed", e);
        }
    }

    /** 오래된 것부터 발행한다. 발행에 실패하면 예외가 나가고 해당 행은 PENDING으로 남는다. */
    public void relay() {
        for (OutboxEvent event : outboxEventRepository.findTop10ByStatusOrderById(OutboxEvent.Status.PENDING)) {
            publisher.publish(event.toMessage());
            event.markPublished();
            outboxEventRepository.save(event);
        }
    }
}
