package com.ceos24.cgv.domain.reservation.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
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

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "cgv.notification", name = "mode", havingValue = "stream")
class ReservationNotificationStream {

    private final StreamOperations<String, String, String> streams;
    private final ReservationNotificationService notifications;
    private final String consumer = UUID.randomUUID().toString();

    @Value("${cgv.notification.stream.key:cgv:reservation:confirmed}")
    private String key;

    @Value("${cgv.notification.stream.group:reservation-notifications}")
    private String group;

    @Value("${cgv.notification.stream.batch-size:16}")
    private int batchSize;

    @Value("${cgv.notification.stream.pending-idle:30s}")
    private Duration pendingIdle;

    private boolean groupReady;
    private String lastPendingId;

    ReservationNotificationStream(StringRedisTemplate redis, ReservationNotificationService notifications) {
        this.streams = redis.opsForStream();
        this.notifications = notifications;
    }

    RecordId append(long reservationId) {
        return Objects.requireNonNull(streams.add(key, Map.of("reservationId", Long.toString(reservationId))));
    }

    @SuppressWarnings("unchecked") // StreamOperations.read accepts generic varargs.
    void consume() {
        ensureGroup();
        try {
            List<MapRecord<String, String, String>> records = streams.read(Consumer.from(group, consumer),
                    StreamReadOptions.empty().count(batchSize), StreamOffset.create(key, ReadOffset.lastConsumed()));
            records.forEach(this::process);
            recoverPending();
        } catch (DataAccessException exception) {
            if (hasRedisError(exception, "NOGROUP")) {
                groupReady = false;
                lastPendingId = null;
            }
            throw exception;
        }
    }

    private void ensureGroup() {
        if (groupReady) {
            return;
        }
        try {
            streams.createGroup(key, ReadOffset.from("0-0"), group);
        } catch (DataAccessException exception) {
            if (!hasRedisError(exception, "BUSYGROUP")) {
                throw exception;
            }
        }
        groupReady = true;
    }

    private void recoverPending() {
        Range<String> range = lastPendingId == null ? Range.unbounded()
                : Range.rightUnbounded(Range.Bound.exclusive(lastPendingId));
        var pending = streams.pending(key, group, range, batchSize, pendingIdle);
        RecordId[] ids = pending.stream().map(PendingMessage::getId).toArray(RecordId[]::new);
        lastPendingId = ids.length < batchSize ? null : ids[ids.length - 1].getValue();
        if (ids.length > 0) {
            streams.claim(key, group, consumer, pendingIdle, ids).forEach(this::process);
        }
    }

    private void process(MapRecord<String, String, String> message) {
        try {
            long reservationId = Long.parseLong(message.getValue().get("reservationId"));
            if (reservationId <= 0) {
                throw new IllegalArgumentException("Reservation ID must be positive");
            }
            notifications.generate(new ReservationConfirmedEvent(reservationId));
            streams.acknowledge(key, group, message.getId());
            log.info("Reservation notification acknowledged reservationId={} messageId={}", reservationId, message.getId());
        } catch (RuntimeException exception) {
            log.warn("Reservation notification remains pending messageId={} consumer={}", message.getId(), consumer, exception);
        }
    }

    private static boolean hasRedisError(DataAccessException exception, String code) {
        String detail = exception.getMostSpecificCause().getMessage();
        return detail != null && detail.startsWith(code + " ");
    }
}
