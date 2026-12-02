package com.ceos.cgv.domain.notification.messaging;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory.ConfirmType;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecovererWithConfirms;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 재시도를 모두 쓴 메시지를 예외 정보와 함께 dead letter exchange 로 옮긴다.
 *
 * Spring Boot 는 MessageRecoverer 빈이 하나 있으면 리스너 재시도 설정(spring.rabbitmq.listener.simple.retry)에 연결한다.
 * 기본 복구기는 메시지를 거절만 해서 큐의 DLX 로 보내므로 DLQ 에 도착해도 왜 실패했는지 알 수 없다.
 * 여기서는 예외 메시지와 스택, 원래 exchange 와 routing key 를 헤더에 붙여 다시 발행해 원인을 보고 재처리할 수 있게 한다.
 *
 * 복구기가 정상 종료하면 원본 메시지는 ack 되어 사라진다. 다시 발행한 메시지가 브로커에 닿지 않았는데 ack 하면 유실되므로
 * confirm 을 기다리는 구현을 쓴다.
 *
 * 재발행이 예외로 끝나면 컨테이너가 원본을 거절(requeue=false)하고, 큐에 걸린 DLX 가 같은 exchange 와 routing key 로 보낸다.
 * 이 대체 경로가 DLQ 에 닿는지는 재발행이 실패한 이유에 달려 있다.
 * - 이유가 목적지와 무관하면(confirm 타임아웃 등) 거절된 원본이 DLQ 에 도착한다. 예외 헤더는 붙지 않는다.
 * - 이유가 목적지 자체이면(DLQ 바인딩이 없어 라우팅에 실패한 경우 등) 거절 경로도 같은 목적지로 가므로 같이 실패한다.
 *   이때 원본은 브로커가 조용히 버려 원본과 DLQ 모두 0건이 된다. DLQ 와 바인딩은 NotificationTopology 가 선언하므로
 *   누군가 바인딩을 지웠을 때만 생기는 경우다.
 * - 연결이 끊긴 경우에는 거절 자체를 보낼 수 없다. 브로커가 ack 되지 않은 원본을 큐에 되돌려 놓으므로 다시 전달된다.
 */
@Slf4j
@Configuration
@ConditionalOnRabbitmqDelivery
public class NotificationDeadLetterConfig {
    @Bean
    public MessageRecoverer notificationDeadLetterRecoverer(RabbitTemplate rabbitTemplate) {
        RepublishMessageRecovererWithConfirms recoverer = new RepublishMessageRecovererWithConfirms(rabbitTemplate,
                NotificationTopology.DEAD_LETTER_EXCHANGE, NotificationTopology.DEAD_LETTER_ROUTING_KEY,
                ConfirmType.CORRELATED) {
            @Override
            public void recover(Message message, Throwable cause) {
                super.recover(message, cause);
                log.atError()
                        .addKeyValue("event", "notification_dead_lettered")
                        .addKeyValue("eventId", message.getMessageProperties().getMessageId())
                        .addKeyValue("deadLetterQueue", NotificationTopology.DEAD_LETTER_QUEUE)
                        .addKeyValue("exception", rootCause(cause).getClass().getName())
                        .log("Notification message exhausted its retries and was moved to the dead letter queue");
            }
        };
        // 스택 트레이스 헤더는 기본으로 붙지 않는다. 원인을 DLQ 에서 바로 볼 수 있도록 켠다.
        recoverer.includeStackTrace(true);
        return recoverer;
    }

    private static Throwable rootCause(Throwable cause) {
        Throwable current = cause;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }
}
