package com.spring_cgv_24th.domain.notification.service;

import com.spring_cgv_24th.domain.notification.event.NotificationEvent;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
public class NotificationService {

    private final Duration processingDelay;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public NotificationService(@Value("${cgv.notification.processing-delay:0ms}") Duration processingDelay,
                               JdbcTemplate jdbc, Clock clock, PlatformTransactionManager transactionManager) {
        this.processingDelay = processingDelay;
        this.jdbc = jdbc;
        this.clock = clock;
        // AFTER_COMMIT 리스너에서 동기 실행할 때도 새 트랜잭션으로 알림을 저장한다.
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Async("notificationExecutor")
    public void processAsync(NotificationEvent event) {
        try {
            process(event);
        } catch (RuntimeException error) {
            log.error("비동기 알림 처리 실패 eventId={}", event.eventId(), error);
        }
    }

    public void process(NotificationEvent event) {
        long started = System.nanoTime();
        if (processingDelay.isPositive()) {
            try {
                Thread.sleep(processingDelay);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("알림 작업이 중단되었습니다.", error);
            }
        }

        transaction.executeWithoutResult(status -> save(event));
        log.info("알림 저장 처리 완료 eventId={} elapsedMs={}", event.eventId(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
    }

    private void save(NotificationEvent event) {
        jdbc.update("""
                insert into notification (event_id, type, member_id, reference_id, created_at)
                values (?, ?, ?, ?, ?)
                on duplicate key update event_id = event_id
                """, event.eventId(), event.type().name(), event.memberId(), event.referenceId(),
                Timestamp.from(clock.instant()));
    }
}
