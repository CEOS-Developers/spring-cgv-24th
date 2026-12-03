package com.ceos24.cgv.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ceos24.cgv.domain.notification.entity.NotificationHistory.Status;
import com.ceos24.cgv.domain.notification.entity.OutboxEvent;
import com.ceos24.cgv.domain.notification.event.PaymentCompletedEvent;
import com.ceos24.cgv.domain.notification.repository.NotificationHistoryRepository;
import com.ceos24.cgv.domain.notification.repository.OutboxEventRepository;
import com.ceos24.cgv.domain.notification.service.MailSender;
import com.ceos24.cgv.domain.notification.stream.OutboxRelay;
import com.ceos24.cgv.domain.notification.stream.PaymentNotificationConsumer;
import com.ceos24.cgv.domain.notification.stream.PaymentNotificationPublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** 실제 Redis(localhost:6379)가 필요하다. REDIS_TEST=true일 때만 실행한다. */
@EnabledIfEnvironmentVariable(named = "REDIS_TEST", matches = "true")
@SpringBootTest(
        properties = {
            "notification.stream.key=test:payment:notification",
            "notification.stream.group=mail",
            // 백그라운드 실행을 끄고 poll()을 직접 호출해 순서를 통제한다
            "notification.consumer.enabled=false",
            "notification.consumer.max-attempts=3",
            "notification.consumer.retry-delay-ms=100",
            "notification.mail.delay-ms=100"
        })
class PaymentNotificationStreamTest {

    private static final String KEY = "test:payment:notification";

    @Autowired
    private PaymentNotificationPublisher publisher;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private OutboxRelay relay;

    @Autowired
    private PaymentNotificationConsumer consumer;

    @Autowired
    private NotificationHistoryRepository historyRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @MockitoSpyBean
    private MailSender mailSender;

    @BeforeEach
    @AfterEach
    void clean() {
        redisTemplate.delete(KEY);
        historyRepository.deleteAll();
        outboxEventRepository.deleteAll();
    }

    @Test
    @DisplayName("Consumer가 멈춘 동안 발행한 메시지는 대기하다가 실행 후 처리된다")
    void processMessagesPublishedWhileStopped() {
        publisher.publish(event(1L));
        publisher.publish(event(2L));
        publisher.publish(event(3L));
        log("published streamSize=%d histories=%d", streamSize(), historyRepository.count());
        verify(mailSender, never()).sendPaymentCompleted(any());

        consumer.poll();

        log("consumed histories=%d pending=%d", historyRepository.count(), pendingCount());
        verify(mailSender, times(3)).sendPaymentCompleted(any());
        assertThat(historyRepository.count()).isEqualTo(3);
        assertThat(pendingCount()).isZero();
    }

    @Test
    @DisplayName("같은 메시지를 3번 전달해도 메일은 한 번만 보내고 기록도 한 건이다")
    void skipDuplicates() {
        publisher.publish(event(10L));
        publisher.publish(event(10L));
        publisher.publish(event(10L));

        consumer.poll();

        log("duplicate streamSize=%d histories=%d pending=%d", streamSize(), historyRepository.count(), pendingCount());
        verify(mailSender, times(1)).sendPaymentCompleted(any());
        assertThat(historyRepository.count()).isEqualTo(1);
        assertThat(pendingCount()).isZero();
    }

    @Test
    @DisplayName("한 번 실패한 메시지는 대기 목록에 남았다가 재시도로 성공한다")
    void retryAfterFailure() throws InterruptedException {
        doThrow(new IllegalStateException("메일 서버 장애 재현"))
                .when(mailSender)
                .sendPaymentCompleted(any());
        publisher.publish(event(20L));
        consumer.poll();
        log("failed once pending=%d histories=%d", pendingCount(), historyRepository.count());
        assertThat(pendingCount()).isEqualTo(1);
        assertThat(historyRepository.count()).isZero();

        doCallRealMethod().when(mailSender).sendPaymentCompleted(any());
        Thread.sleep(200);
        consumer.poll();

        log("retried pending=%d", pendingCount());
        verify(mailSender, times(2)).sendPaymentCompleted(any());
        assertThat(historyRepository.existsByPaymentIdAndStatus(20L, Status.SENT)).isTrue();
        assertThat(pendingCount()).isZero();
    }

    @Test
    @DisplayName("계속 실패하면 3번 시도한 뒤 FAILED로 기록하고 대기 목록에서 뺀다")
    void giveUpAfterMaxAttempts() throws InterruptedException {
        doThrow(new IllegalStateException("메일 서버 장애 재현"))
                .when(mailSender)
                .sendPaymentCompleted(any());
        publisher.publish(event(30L));

        for (int i = 0; i < 5; i++) {
            consumer.poll();
            Thread.sleep(200);
        }

        log("gave up pending=%d streamSize=%d", pendingCount(), streamSize());
        verify(mailSender, times(3)).sendPaymentCompleted(any());
        assertThat(historyRepository.existsByPaymentIdAndStatus(30L, Status.FAILED))
                .isTrue();
        assertThat(pendingCount()).isZero();
    }

    @Test
    @DisplayName("outbox의 알림이 Relay와 Stream을 거쳐 발송까지 이어진다")
    void outboxToMail() {
        outboxEventRepository.save(new OutboxEvent(40L, 1L, "stream@cgv.com", 7000L));

        relay.relay();
        consumer.poll();

        assertThat(historyRepository.existsByPaymentIdAndStatus(40L, Status.SENT))
                .isTrue();
        assertThat(pendingCount()).isZero();
    }

    private PaymentCompletedEvent event(Long paymentId) {
        return new PaymentCompletedEvent(paymentId, 1L, "stream@cgv.com", 7000L);
    }

    private long streamSize() {
        return redisTemplate.opsForStream().size(KEY);
    }

    private long pendingCount() {
        return redisTemplate.opsForStream().pending(KEY, "mail").getTotalPendingMessages();
    }

    private void log(String format, Object... args) {
        System.out.println("MEASURE " + String.format(format, args));
    }
}
