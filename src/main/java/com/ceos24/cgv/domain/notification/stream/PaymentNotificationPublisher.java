package com.ceos24.cgv.domain.notification.stream;

import com.ceos24.cgv.domain.notification.event.PaymentCompletedEvent;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 결제가 커밋되면 Redis Stream에 알림 메시지를 발행한다(Producer). */
@Slf4j
@Component
@ConditionalOnProperty(name = "notification.transport", havingValue = "stream")
public class PaymentNotificationPublisher {

    private final StringRedisTemplate redisTemplate;
    private final String streamKey;

    public PaymentNotificationPublisher(
            StringRedisTemplate redisTemplate, @Value("${notification.stream.key}") String streamKey) {
        this.redisTemplate = redisTemplate;
        this.streamKey = streamKey;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(PaymentCompletedEvent event) {
        try {
            Map<String, String> message = Map.of(
                    "paymentId", String.valueOf(event.paymentId()),
                    "memberId", String.valueOf(event.memberId()),
                    "email", event.email(),
                    "amount", String.valueOf(event.amount()));
            var recordId = redisTemplate.opsForStream().add(streamKey, message);
            log.info("notification_published paymentId={} recordId={}", event.paymentId(), recordId);
        } catch (Exception e) {
            // 결제는 이미 커밋됐으므로 요청은 실패시키지 않는다. 이 알림은 유실된다(Outbox 미적용).
            log.error("notification_publish_failed paymentId={}", event.paymentId(), e);
        }
    }
}
