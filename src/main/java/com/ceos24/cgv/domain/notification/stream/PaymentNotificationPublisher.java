package com.ceos24.cgv.domain.notification.stream;

import com.ceos24.cgv.domain.notification.event.PaymentCompletedEvent;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Redis Stream에 알림 메시지를 발행한다(Producer). 실패하면 예외를 그대로 던진다. */
@Slf4j
@Component
public class PaymentNotificationPublisher {

    private final StringRedisTemplate redisTemplate;
    private final String streamKey;

    public PaymentNotificationPublisher(
            StringRedisTemplate redisTemplate, @Value("${notification.stream.key}") String streamKey) {
        this.redisTemplate = redisTemplate;
        this.streamKey = streamKey;
    }

    public void publish(PaymentCompletedEvent event) {
        Map<String, String> message = Map.of(
                "paymentId", String.valueOf(event.paymentId()),
                "memberId", String.valueOf(event.memberId()),
                "email", event.email(),
                "amount", String.valueOf(event.amount()));
        var recordId = redisTemplate.opsForStream().add(streamKey, message);
        log.info("notification_published paymentId={} recordId={}", event.paymentId(), recordId);
    }
}
