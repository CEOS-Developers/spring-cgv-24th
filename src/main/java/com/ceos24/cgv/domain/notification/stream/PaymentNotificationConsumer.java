package com.ceos24.cgv.domain.notification.stream;

import com.ceos24.cgv.domain.notification.entity.NotificationHistory;
import com.ceos24.cgv.domain.notification.entity.NotificationHistory.Status;
import com.ceos24.cgv.domain.notification.event.PaymentCompletedEvent;
import com.ceos24.cgv.domain.notification.repository.NotificationHistoryRepository;
import com.ceos24.cgv.domain.notification.service.MailSender;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Redis Stream의 알림 메시지를 읽어 메일을 보낸다(Consumer).
 * 성공하면 ACK, 실패하면 ACK하지 않고 남겨 두었다가 다시 시도한다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "notification.transport", havingValue = "stream")
public class PaymentNotificationConsumer {

    private static final String CONSUMER_NAME = "consumer-1";
    private static final int BATCH_SIZE = 10;

    private final StringRedisTemplate redisTemplate;
    private final NotificationHistoryRepository historyRepository;
    private final MailSender mailSender;
    private final String streamKey;
    private final String group;
    private final boolean enabled;
    private final int maxAttempts;
    private final Duration retryDelay;

    // 메일 지연이 예매 만료 같은 다른 @Scheduled 작업을 막지 않도록 전용 스레드를 쓴다
    private final ScheduledExecutorService worker =
            Executors.newSingleThreadScheduledExecutor(task -> new Thread(task, "notification-consumer"));

    public PaymentNotificationConsumer(
            StringRedisTemplate redisTemplate,
            NotificationHistoryRepository historyRepository,
            MailSender mailSender,
            @Value("${notification.stream.key}") String streamKey,
            @Value("${notification.stream.group}") String group,
            @Value("${notification.consumer.enabled}") boolean enabled,
            @Value("${notification.consumer.max-attempts}") int maxAttempts,
            @Value("${notification.consumer.retry-delay-ms}") long retryDelayMs) {
        this.redisTemplate = redisTemplate;
        this.historyRepository = historyRepository;
        this.mailSender = mailSender;
        this.streamKey = streamKey;
        this.group = group;
        this.enabled = enabled;
        this.maxAttempts = maxAttempts;
        this.retryDelay = Duration.ofMillis(retryDelayMs);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!enabled) {
            log.info("notification_consumer_disabled");
            return;
        }
        worker.scheduleWithFixedDelay(this::pollSafely, 0, 1, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void stop() {
        worker.shutdown();
    }

    private void pollSafely() {
        try {
            poll();
        } catch (Exception e) {
            // 예외가 밖으로 나가면 반복 실행이 멈춘다
            log.error("notification_poll_failed", e);
        }
    }

    /** 실패해 남은 메시지를 먼저 처리하고, 새 메시지를 읽는다. */
    public void poll() {
        createGroupIfAbsent();
        retryPending();

        List<MapRecord<String, Object, Object>> records = streams().read(
                Consumer.from(group, CONSUMER_NAME),
                StreamReadOptions.empty().count(BATCH_SIZE),
                StreamOffset.create(streamKey, ReadOffset.lastConsumed()));
        if (records != null) {
            records.forEach(this::process);
        }
    }

    private void retryPending() {
        for (PendingMessage pending : streams().pending(streamKey, group, Range.unbounded(), BATCH_SIZE)) {
            if (pending.getElapsedTimeSinceLastDelivery().compareTo(retryDelay) < 0) {
                continue;
            }
            // XCLAIM은 다시 가져오면서 전달 횟수를 1 늘린다
            List<MapRecord<String, Object, Object>> claimed =
                    streams().claim(streamKey, group, CONSUMER_NAME, retryDelay, pending.getId());
            for (MapRecord<String, Object, Object> record : claimed) {
                if (pending.getTotalDeliveryCount() >= maxAttempts) {
                    giveUp(record);
                } else {
                    process(record);
                }
            }
        }
    }

    private void process(MapRecord<String, Object, Object> record) {
        try {
            PaymentCompletedEvent event = toEvent(record.getValue());
            if (historyRepository.existsByPaymentIdAndStatus(event.paymentId(), Status.SENT)) {
                log.info("notification_duplicate_skipped paymentId={} recordId={}", event.paymentId(), record.getId());
            } else {
                mailSender.sendPaymentCompleted(event);
                save(event.paymentId(), Status.SENT);
            }
            acknowledge(record.getId());
        } catch (Exception e) {
            log.warn("notification_process_failed recordId={}", record.getId(), e);
        }
    }

    /** 재시도 횟수를 다 쓴 메시지는 실패로 기록하고 대기 목록에서 뺀다. 원본은 Stream에 남는다. */
    private void giveUp(MapRecord<String, Object, Object> record) {
        Long paymentId = toEvent(record.getValue()).paymentId();
        if (!historyRepository.existsByPaymentIdAndStatus(paymentId, Status.SENT)) {
            save(paymentId, Status.FAILED);
        }
        acknowledge(record.getId());
        log.error("notification_gave_up paymentId={} recordId={}", paymentId, record.getId());
    }

    private void save(Long paymentId, Status status) {
        NotificationHistory history = historyRepository
                .findByPaymentId(paymentId)
                .orElseGet(() -> new NotificationHistory(paymentId, status));
        history.changeStatus(status);
        historyRepository.save(history);
    }

    private void acknowledge(RecordId recordId) {
        streams().acknowledge(streamKey, group, recordId);
    }

    private void createGroupIfAbsent() {
        try {
            // 처음(0)부터 읽어, Consumer가 켜지기 전에 발행된 메시지도 처리한다
            streams().createGroup(streamKey, ReadOffset.from("0"), group);
        } catch (Exception e) {
            if (!String.valueOf(e.getCause()).contains("BUSYGROUP")) {
                throw e;
            }
        }
    }

    private PaymentCompletedEvent toEvent(Map<Object, Object> value) {
        return new PaymentCompletedEvent(
                Long.valueOf((String) value.get("paymentId")),
                Long.valueOf((String) value.get("memberId")),
                (String) value.get("email"),
                Long.valueOf((String) value.get("amount")));
    }

    private StreamOperations<String, Object, Object> streams() {
        return redisTemplate.opsForStream();
    }
}
