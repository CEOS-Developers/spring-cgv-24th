package com.ceos.cgv.domain.notification.outbox.relay;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.config.NotificationOutboxProperties;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationMessage;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationPublisher;
import com.ceos.cgv.domain.notification.outbox.NotificationOutbox;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxRepository;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.List;

/**
 * 커밋된 outbox 행을 읽어 RabbitMQ 로 발행한다.
 *
 * 인스턴스가 하나라는 가정으로 만들었다. 행을 선점하는 잠금(SELECT ... FOR UPDATE SKIP LOCKED)이나 분산 락이 없어서
 * 인스턴스가 둘 이상이면 같은 행을 동시에 발행해 메시지가 중복될 수 있다. 중복은 컨슈머의 중복 방지가 받아 주지만
 * 여러 대로 늘린다면 행 선점을 먼저 추가해야 한다.
 *
 * 브로커를 기다리는 동안 DB 트랜잭션을 열지 않는다. 발행이 끝난 뒤 행마다 짧은 트랜잭션으로 결과를 기록한다.
 * 발행은 성공했는데 기록 전에 서버가 멈추면 행이 PENDING 으로 남아 같은 이벤트가 한 번 더 발행된다(at-least-once).
 */
@Slf4j
@Component
@ConditionalOnRabbitmqDelivery
@RequiredArgsConstructor
public class NotificationOutboxRelay {
    private final NotificationOutboxRepository repository;
    private final NotificationOutboxRecorder recorder;
    private final ReservationNotificationPublisher publisher;
    private final NotificationOutboxProperties properties;
    private final ObjectMapper mapper;
    private final Clock clock;

    /** 발행 시각이 된 PENDING 행을 id 순서로 발행하고 이번에 발행에 성공한 개수를 돌려준다. */
    public int relayPending() {
        List<NotificationOutbox> due = repository.findByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(
                NotificationOutboxStatus.PENDING, clock.instant(), PageRequest.of(0, properties.batchSize()));
        int published = 0;
        for (NotificationOutbox row : due) {
            try {
                publisher.publish(mapper.readValue(row.getPayload(), ReservationNotificationMessage.class));
            } catch (RuntimeException exception) {
                recorder.recordFailure(row.getId(), exception);
                // 브로커가 내려가 있을 가능성이 크므로 이번 주기의 나머지는 건드리지 않는다. 뒤의 행들이 한꺼번에 시도 횟수를 쓰지 않는다.
                // 실패한 행은 백오프 동안 조회 대상에서 빠지므로 다음 주기에는 뒤의 행이 먼저 나가고, 행 사이의 발행 순서는 보장하지 않는다.
                break;
            }
            try {
                recorder.recordPublished(row.getId());
            } catch (RuntimeException exception) {
                log.atError()
                        .addKeyValue("event", "notification_outbox_record_failed")
                        .addKeyValue("eventId", row.getEventId())
                        .addKeyValue("exception", exception.getClass().getName())
                        .log("Notification was published but the outbox row could not be marked and may be published again");
                break;
            }
            published++;
        }
        return published;
    }
}
