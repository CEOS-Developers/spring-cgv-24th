package com.spring_cgv_24th.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.spring_cgv_24th.domain.reservation.dto.ReservationReqDTO;
import com.spring_cgv_24th.domain.reservation.service.ReservationService;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ReservationExpirationIntegrationTest {

    private static final String CONSUMER_ID = "reservationExpirationConsumer";
    private static final String WAIT_QUEUE = "cgv.reservations.expiration.wait.1000";
    private static final String EXPIRED_QUEUE = "cgv.reservations.expiration";

    @Nested
    @EnabledIfEnvironmentVariable(named = "CGV_TEST_RABBITMQ", matches = "true")
    @TestPropertySource(properties = "cgv.reservation.expiration.consumer-enabled=false")
    class WithBroker extends ExpirationScenario {

        @Autowired private RabbitAdmin admin;
        @Autowired private RabbitTemplate rabbit;
        @Autowired private RabbitListenerEndpointRegistry listeners;
        @Autowired private PlatformTransactionManager transactionManager;

        @BeforeEach
        void prepareQueues() {
            admin.initialize();
            admin.purgeQueue(WAIT_QUEUE);
            admin.purgeQueue(EXPIRED_QUEUE);
        }

        @Test
        void unpaidReservationExpiresThroughDelayedMessageWithoutScheduler() throws Exception {
            startConsumer();
            long reservationId = reserve(memberId);
            passPaymentDeadline(reservationId);
            long started = System.nanoTime();

            await("미결제 예매 만료", () -> status(reservationId).equals("EXPIRED"));

            assertThat(seatHolder()).isNull();
            System.out.printf("reservation expiration delay=1000ms expiredAfterMs=%d scheduler=off%n",
                    Duration.ofNanos(System.nanoTime() - started).toMillis());
        }

        @Test
        void expirationWaitsInQueueWhileConsumerIsStopped() throws Exception {
            long reservationId = reserve(memberId);
            passPaymentDeadline(reservationId);

            await("만료 메시지 대기", () -> ready(EXPIRED_QUEUE) == 1);
            assertThat(status(reservationId)).isEqualTo("PENDING_PAYMENT");
            System.out.printf("reservation expiration consumer=stop ready=%d status=%s%n",
                    ready(EXPIRED_QUEUE), status(reservationId));

            startConsumer();
            await("미결제 예매 만료", () -> status(reservationId).equals("EXPIRED"));
            assertThat(seatHolder()).isNull();
            System.out.printf("reservation expiration consumer=start ready=%d status=%s%n",
                    ready(EXPIRED_QUEUE), status(reservationId));
        }

        @Test
        void paidReservationKeepsItsSeat() throws Exception {
            long reservationId = reserve(memberId);
            passPaymentDeadline(reservationId);
            jdbc.update("update reservation set status = 'CONFIRMED' where reservation_id = ?", reservationId);

            consumeExpiredMessage();

            assertThat(status(reservationId)).isEqualTo("CONFIRMED");
            assertThat(seatHolder()).isEqualTo(reservationId);
        }

        @Test
        void messageArrivingBeforeDeadlineDoesNotExpireReservation() throws Exception {
            long reservationId = reserve(memberId);

            consumeExpiredMessage();

            assertThat(status(reservationId)).isEqualTo("PENDING_PAYMENT");
            assertThat(seatHolder()).isEqualTo(reservationId);
        }

        @Test
        void redeliveredMessageDoesNotReleaseSeatReservedByAnotherMember() throws Exception {
            long expired = reserve(memberId);
            passPaymentDeadline(expired);
            consumeExpiredMessage();
            assertThat(status(expired)).isEqualTo("EXPIRED");

            long rebooked = reserve(otherMemberId);
            admin.purgeQueue(WAIT_QUEUE);
            passPaymentDeadline(rebooked);
            for (int i = 0; i < 10; i++) {
                rabbit.convertAndSend(EXPIRED_QUEUE, expired);
            }
            startConsumer();
            awaitDrained();

            assertThat(status(rebooked)).isEqualTo("PENDING_PAYMENT");
            assertThat(seatHolder()).isEqualTo(rebooked);
            System.out.printf("reservation expiration redelivered=10 rebookedStatus=%s seatKept=%s%n",
                    status(rebooked), Objects.equals(seatHolder(), rebooked));
        }

        @Test
        void rolledBackReservationPublishesNothing() throws Exception {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                reserve(memberId);
                status.setRollbackOnly();
            });

            Thread.sleep(500);
            assertThat(ready(WAIT_QUEUE)).isZero();
            assertThat(ready(EXPIRED_QUEUE)).isZero();
        }

        private void consumeExpiredMessage() throws InterruptedException {
            await("만료 메시지 대기", () -> ready(EXPIRED_QUEUE) == 1);
            startConsumer();
            awaitDrained();
        }

        // stop()은 처리 중이던 메시지까지 끝낸 뒤 반환하므로 이후 DB 상태를 바로 검증할 수 있다.
        private void awaitDrained() throws InterruptedException {
            await("만료 메시지 소비", () -> ready(EXPIRED_QUEUE) == 0);
            consumer().stop();
            assertThat(ready(EXPIRED_QUEUE)).isZero();
        }

        private void startConsumer() {
            consumer().start();
        }

        private MessageListenerContainer consumer() {
            return Objects.requireNonNull(listeners.getListenerContainer(CONSUMER_ID), CONSUMER_ID);
        }

        private long ready(String queue) {
            QueueInformation info = admin.getQueueInfo(queue);
            assertThat(info).as(queue).isNotNull();
            return info.getMessageCount();
        }

        @AfterEach
        void finishScenario() {
            MessageListenerContainer container = listeners.getListenerContainer(CONSUMER_ID);
            if (container != null) {
                container.stop();
            }
        }
    }

    @Nested
    @TestPropertySource(properties = {
            "cgv.reservation.expiration.consumer-enabled=false",
            "spring.rabbitmq.host=127.0.0.1",
            "spring.rabbitmq.port=1",
            "spring.rabbitmq.addresses="
    })
    class WithoutBroker extends ExpirationScenario {

        @Test
        void schedulerReleasesSeatWhenMessageCouldNotBePublished() {
            long reservationId = reserve(memberId);
            assertThat(status(reservationId)).isEqualTo("PENDING_PAYMENT");
            passPaymentDeadline(reservationId);

            reservationService.releaseUnpaidSeats();

            assertThat(status(reservationId)).isEqualTo("EXPIRED");
            assertThat(seatHolder()).isNull();
        }
    }

    @SpringBootTest(properties = {
            "cgv.reservation.expiration.messaging-enabled=true",
            "cgv.reservation.expiration.delay=1s"
    })
    abstract static class ExpirationScenario {

        @Autowired ReservationService reservationService;
        @Autowired JdbcTemplate jdbc;
        @Autowired Clock clock;

        long memberId;
        long otherMemberId;
        private long theaterId;
        private long auditoriumId;
        private long movieId;
        private long screeningId;
        private long seatId;

        @BeforeEach
        void setUpReservation() {
            memberId = createMember();
            otherMemberId = createMember();
            theaterId = insert("insert into theater (name, address) values ('만료 영화관', '테스트')");
            long typeId = jdbc.queryForObject(
                    "select auditorium_type_id from auditorium_type where kind = 'GENERAL'", Long.class);
            auditoriumId = insert("insert into auditorium (theater_id, type_id, name) values (?, ?, '1관')",
                    theaterId, typeId);
            movieId = insert("insert into movie (title, duration_minutes, age_rating) values ('만료 영화', 90, 'ALL')");
            LocalDateTime start = LocalDateTime.now(clock).plusHours(1);
            screeningId = insert("insert into screening (movie_id, auditorium_id, starts_at, ends_at) values (?, ?, ?, ?)",
                    movieId, auditoriumId, start, start.plusMinutes(90));
            seatId = insert("insert into screening_seat (screening_id, row_no, column_no, price) values (?, 1, 1, 14000)",
                    screeningId);
        }

        long reserve(long member) {
            return reservationService.createReservation(member,
                    new ReservationReqDTO.CreateReservationDTO(screeningId, List.of(seatId))).reservationId();
        }

        void passPaymentDeadline(long reservationId) {
            jdbc.update("update reservation set expires_at = ? where reservation_id = ?",
                    LocalDateTime.now(clock).minusSeconds(1), reservationId);
        }

        String status(long reservationId) {
            return jdbc.queryForObject("select status from reservation where reservation_id = ?",
                    String.class, reservationId);
        }

        Long seatHolder() {
            return jdbc.queryForObject("select reservation_id from screening_seat where screening_seat_id = ?",
                    Long.class, seatId);
        }

        void await(String description, BooleanSupplier condition) throws InterruptedException {
            long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
            while (!condition.getAsBoolean()) {
                assertThat(System.nanoTime()).as(description).isLessThan(deadline);
                Thread.sleep(20);
            }
        }

        private long createMember() {
            return insert("insert into member (email, name, password_hash, role) values (?, '만료 회원', 'unused', 'USER')",
                    UUID.randomUUID() + "@expiration.test");
        }

        private long insert(String sql, Object... parameters) {
            var key = new GeneratedKeyHolder();
            jdbc.update(connection -> {
                var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                for (int i = 0; i < parameters.length; i++) {
                    statement.setObject(i + 1, parameters[i]);
                }
                return statement;
            }, key);
            return Objects.requireNonNull(key.getKey()).longValue();
        }

        @AfterEach
        void cleanUpReservation() {
            jdbc.update("update screening_seat set reservation_id = null where screening_id = ?", screeningId);
            jdbc.update("delete from reservation_seat where screening_seat_id = ?", seatId);
            jdbc.update("delete from reservation where screening_id = ?", screeningId);
            jdbc.update("delete from screening_seat where screening_id = ?", screeningId);
            jdbc.update("delete from screening where screening_id = ?", screeningId);
            jdbc.update("delete from movie where movie_id = ?", movieId);
            jdbc.update("delete from auditorium where auditorium_id = ?", auditoriumId);
            jdbc.update("delete from theater where theater_id = ?", theaterId);
            jdbc.update("delete from member where member_id in (?, ?)", memberId, otherMemberId);
        }
    }
}
