package com.ceos.cgv.domain.notification.outbox.relay;

import com.ceos.cgv.domain.notification.config.ConditionalOnRabbitmqDelivery;
import com.ceos.cgv.domain.notification.config.NotificationOutboxProperties;
import com.ceos.cgv.domain.notification.messaging.NotificationPublishException;
import com.ceos.cgv.domain.notification.messaging.NotificationPublishFailure;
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
import java.time.Instant;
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
 *
 * 한 주기의 처리 시간에는 상한(relayMaxDuration)이 있다. 행마다 연결과 confirm 을 기다리므로 발행이 느리지만 성공하는 동안에는
 * break 가 걸리지 않아 한 주기가 길어지고, 같은 스케줄러를 쓰는 좌석 홀드와 매점 만료 정리가 밀린다. 상한은 행과 행 사이에서
 * 확인하므로 마지막 행 하나의 발행 시간(connection-timeout 과 confirmTimeout)만큼은 넘을 수 있다. 남은 행은 다음 주기에 이어서 나간다.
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
        Instant startedAt = clock.instant();
        Instant deadline = startedAt.plus(properties.relayMaxDuration());
        List<NotificationOutbox> due = repository.findByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(
                NotificationOutboxStatus.PENDING, startedAt, PageRequest.of(0, properties.batchSize()));
        int published = 0;
        for (int index = 0; index < due.size(); index++) {
            // 첫 행은 항상 처리한다. 조회가 오래 걸려도 한 주기에 한 행은 나가야 뒤처진 행이 영영 밀리지 않는다.
            if (index > 0 && !clock.instant().isBefore(deadline)) {
                log.atWarn()
                        .addKeyValue("event", "notification_outbox_relay_budget_exceeded")
                        .addKeyValue("published", published)
                        .addKeyValue("remaining", due.size() - index)
                        .addKeyValue("relayMaxDuration", properties.relayMaxDuration())
                        .log("Notification outbox relay stopped early because the time budget for one cycle was used up");
                break;
            }
            NotificationOutbox row = due.get(index);
            try {
                publisher.publish(read(row));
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

    /** 저장된 payload 는 몇 번을 읽어도 같은 결과이므로 읽지 못하면 영구 실패로 다룬다. */
    private ReservationNotificationMessage read(NotificationOutbox row) {
        try {
            return mapper.readValue(row.getPayload(), ReservationNotificationMessage.class);
        } catch (RuntimeException exception) {
            throw new NotificationPublishException("Outbox payload could not be read: eventId=" + row.getEventId(),
                    exception, NotificationPublishFailure.PERMANENT);
        }
    }
}
