package com.ceos24.cgv.domain.reservation.notification;

import com.ceos24.cgv.CgvApplication;
import com.ceos24.cgv.domain.cinema.entity.Auditorium;
import com.ceos24.cgv.domain.cinema.entity.AuditoriumType;
import com.ceos24.cgv.domain.cinema.entity.AuditoriumTypeCategory;
import com.ceos24.cgv.domain.cinema.entity.Cinema;
import com.ceos24.cgv.domain.cinema.entity.Seat;
import com.ceos24.cgv.domain.movie.entity.Movie;
import com.ceos24.cgv.domain.payment.client.TossPaymentClient;
import com.ceos24.cgv.domain.payment.client.dto.TossPaymentResponse;
import com.ceos24.cgv.domain.payment.dto.request.PaymentConfirmRequest;
import com.ceos24.cgv.domain.payment.service.PaymentTransactionService;
import com.ceos24.cgv.domain.reservation.dto.request.ReservationCreateRequest;
import com.ceos24.cgv.domain.reservation.dto.response.ReservationCreateResponse;
import com.ceos24.cgv.domain.reservation.entity.ReservationStatus;
import com.ceos24.cgv.domain.reservation.service.ReservationService;
import com.ceos24.cgv.domain.screening.entity.Screening;
import com.ceos24.cgv.domain.user.entity.UserEntity;
import com.ceos24.cgv.global.jwt.JwtTokenProvider;
import jakarta.persistence.EntityManagerFactory;
import org.aopalliance.intercept.MethodInterceptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.aop.framework.Advised;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReservationNotificationFlowTest {

    private static final String GROUP = "reservation-notifications";
    private static final String DELAY = "--cgv.notification.simulated-delay=1s";
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void 같은_예매_승인에서_동기와_비동기의_HTTP응답과_알림완료_시간을_비교한다() throws Exception {
        List<Timing> sync = measure("sync");
        List<Timing> async = measure("async");
        System.out.println("WEEK8 sync " + sync);
        System.out.println("WEEK8 async " + async);
        assertTrue(medianResponse(sync) - medianResponse(async) >= 500, "Async should reduce approval response latency");
        assertTrue(async.stream().allMatch(timing -> timing.notificationMs() >= 950));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "CGV_REDIS_TEST_PORT", matches = "[0-9]+")
    void 레디스_발행_실패와_소비_중단에서_복구하고_중복을_제거한다() throws Exception {
        String database = "week8-" + UUID.randomUUID();
        String key = "cgv:test:" + database;
        long reservationId;
        try (var app = start(database, "stream", key, false)) {
            var fixture = prepare(app);
            reservationId = fixture.reservation().reservationId();
            var outbox = app.getBean(ReservationNotificationOutboxRepository.class);
            assertApprovalRollsBack(app, fixture, outbox);

            var redis = app.getBean(StringRedisTemplate.class);
            redis.opsForValue().set(key, "forces XADD to fail");
            assertApproval(app, fixture);
            await(() -> outbox.findById(reservationId).orElseThrow().getLastError() != null);
            assertNull(outbox.findById(reservationId).orElseThrow().getPublishedAt());
            assertEquals(0, notificationCount(app, reservationId));
            System.out.println("WEEK8 publish failure: approval=200, outbox remains queued, notification rows=0");

            redis.delete(key);
            await(() -> outbox.findById(reservationId).orElseThrow().getPublishedAt() != null);
            assertApproval(app, fixture); // replay the same payment approval
            assertEquals(1L, redis.opsForStream().size(key));
            assertEquals(0, notificationCount(app, reservationId));
            assertTrue(outbox.findById(reservationId).orElseThrow().getAttempts() >= 2);
            System.out.println("WEEK8 consumer disabled: stream entries=1, notification rows=0");
        }

        try (var app = start(database, "stream", key, true)) {
            var redis = app.getBean(StringRedisTemplate.class);
            try {
                await(() -> notificationCount(app, reservationId) == 1 && pending(redis, key) == 0);
                System.out.println("WEEK8 consumer resumed: notification rows=1, pending=0");

                var stream = app.getBean(ReservationNotificationStream.class);
                stream.append(reservationId);
                String lastDuplicate = stream.append(reservationId).getValue();
                await(() -> lastDuplicate.equals(redis.opsForStream().groups(key).get(0).lastDeliveredId())
                        && pending(redis, key) == 0);
                assertEquals(1, notificationCount(app, reservationId));
                System.out.println("WEEK8 duplicate XADDs acknowledged: stream entries=3, notification rows=1");

                var jdbc = app.getBean(JdbcClient.class);
                var second = prepare(app);
                long secondId = second.reservation().reservationId();
                jdbc.sql("ALTER TABLE reservation_notification RENAME TO unavailable_notification").update();
                try {
                    assertApproval(app, second);
                    await(() -> redis.opsForStream().pending(key, GROUP, Range.unbounded(), 10).stream()
                            .anyMatch(message -> message.getTotalDeliveryCount() >= 2));
                    assertEquals(1, pending(redis, key));
                    System.out.println("WEEK8 notification write failed: pending=1, delivery count >= 2");
                } finally {
                    jdbc.sql("ALTER TABLE unavailable_notification RENAME TO reservation_notification").update();
                }
                await(() -> notificationCount(app, secondId) == 1 && pending(redis, key) == 0);
                System.out.println("WEEK8 pending entry reclaimed: notification rows=1, pending=0");
            } finally {
                app.getBean("reservationNotificationScheduler", ThreadPoolTaskScheduler.class).shutdown();
                redis.delete(key);
            }
        }
    }

    private static void assertApprovalRollsBack(ConfigurableApplicationContext app, Fixture fixture,
                                                ReservationNotificationOutboxRepository outbox) throws Exception {
        long reservationId = fixture.reservation().reservationId();
        var transactions = (Advised) app.getBean(PaymentTransactionService.class);
        MethodInterceptor failure = invocation -> {
            Object result = invocation.proceed();
            if (invocation.getMethod().getName().equals("complete")) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void beforeCommit(boolean readOnly) {
                        if (outbox.findById(reservationId).isEmpty()) {
                            throw new AssertionError("Outbox insert must run in the approval transaction");
                        }
                        throw new IllegalStateException("Simulated approval commit failure");
                    }
                });
            }
            return result;
        };
        transactions.addAdvice(failure);
        try {
            assertEquals(502, approve(app, fixture).statusCode());
            assertFalse(outbox.existsById(reservationId));
            assertEquals(ReservationStatus.PENDING_PAYMENT, app.getBean(ReservationService.class)
                    .getReservation(fixture.username(), reservationId).status());
            System.out.println("WEEK8 rollback: approval=502, reservation=PENDING_PAYMENT, outbox rows=0");
        } finally {
            transactions.removeAdvice(failure);
        }
    }

    private static List<Timing> measure(String mode) throws Exception {
        try (var app = start("week8-" + mode, mode, "unused", false, DELAY)) {
            var timings = new ArrayList<Timing>();
            for (int sample = 0; sample < 4; sample++) {
                var fixture = prepare(app);
                long started = System.nanoTime();
                assertApproval(app, fixture);
                long responseMs = elapsedMillis(started);
                await(() -> notificationCount(app, fixture.reservation().reservationId()) == 1);
                if (sample > 0) {
                    timings.add(new Timing(responseMs, elapsedMillis(started)));
                }
            }
            return timings;
        }
    }

    private static ConfigurableApplicationContext start(String database, String mode, String key, boolean consumer,
                                                         String... extraArgs) {
        var args = new ArrayList<>(List.of("--server.address=127.0.0.1", "--server.port=0", "--management.server.port=-1",
                "--spring.datasource.url=jdbc:h2:mem:" + database + ";MODE=MySQL;DB_CLOSE_DELAY=-1",
                "--spring.jpa.hibernate.ddl-auto=update", "--spring.data.redis.host=127.0.0.1",
                "--spring.data.redis.port=" + System.getenv().getOrDefault("CGV_REDIS_TEST_PORT", "6379"),
                "--spring.data.redis.password=", "--spring.data.redis.timeout=2s", "--spring.cache.type=none",
                "--logging.file.name=build/week8-notification-test.log", "--cgv.notification.mode=" + mode,
                "--cgv.notification.stream.key=" + key, "--cgv.notification.stream.consumer-enabled=" + consumer,
                "--cgv.notification.stream.poll-delay=100ms", "--cgv.notification.stream.pending-idle=500ms",
                "--cgv.notification.stream.publish-retry-delay=300ms"));
        args.addAll(List.of(extraArgs));
        return new SpringApplicationBuilder(CgvApplication.class, FakeToss.class).profiles("test").run(args.toArray(String[]::new));
    }

    private static Fixture prepare(ConfigurableApplicationContext app) {
        var em = SharedEntityManagerCreator.createSharedEntityManager(app.getBean(EntityManagerFactory.class));
        var tx = new TransactionTemplate(app.getBean(PlatformTransactionManager.class));
        String username = "week8-" + UUID.randomUUID();
        var request = tx.execute(status -> {
            var user = UserEntity.createLocalUser(username, "encoded", "예매자");
            var cinema = Cinema.create("테스트 영화관", "주소", "서울");
            var type = AuditoriumType.create(username, AuditoriumTypeCategory.NORMAL, 1, 1);
            var auditorium = Auditorium.create(cinema, type, "상영관");
            var movie = Movie.create("테스트 영화", LocalDate.now());
            var start = LocalDateTime.now().plusDays(1);
            var screening = Screening.create(auditorium, movie, start, start.plusHours(2), 15_000);
            var seat = Seat.create(auditorium, 1, 1);
            List.of(user, cinema, type, auditorium, movie, screening, seat).forEach(em::persist);
            return new ReservationCreateRequest(screening.getId(), List.of(seat.getId()));
        });
        var reservation = app.getBean(ReservationService.class).createReservation(username, request);
        var pgResponse = new TossPaymentResponse("pg-" + reservation.paymentId(), reservation.orderId(), "DONE", "카드", "KRW",
                reservation.totalAmount(), reservation.totalAmount(), OffsetDateTime.now(), "tx-" + reservation.paymentId(), List.of());
        var toss = app.getBean(TossPaymentClient.class);
        when(toss.confirm(any(), anyString())).thenReturn(pgResponse);
        when(toss.getPayment(pgResponse.paymentKey())).thenReturn(pgResponse);
        return new Fixture(username, reservation, pgResponse.paymentKey());
    }

    private static void assertApproval(ConfigurableApplicationContext app, Fixture fixture) throws Exception {
        var response = approve(app, fixture);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(fixture.reservation().reservationId().longValue(), JSON.readTree(response.body()).at("/result/reservationId").asLong());
    }

    private static HttpResponse<String> approve(ConfigurableApplicationContext app, Fixture fixture) throws Exception {
        var confirmation = new PaymentConfirmRequest(fixture.paymentKey(), fixture.reservation().orderId(), fixture.reservation().totalAmount());
        String token = app.getBean(JwtTokenProvider.class).createAccessToken(fixture.username(), "ROLE_USER");
        int port = app.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/me/payments/confirm"))
                .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                .header("Idempotency-Key", "approval-" + fixture.reservation().reservationId())
                .timeout(Duration.ofSeconds(10)).POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(confirmation))).build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static long pending(StringRedisTemplate redis, String key) {
        return redis.opsForStream().pending(key, GROUP).getTotalPendingMessages();
    }

    private static long notificationCount(ConfigurableApplicationContext app, long id) {
        return app.getBean(JdbcClient.class).sql("SELECT COUNT(*) FROM reservation_notification WHERE reservation_id = :id")
                .param("id", id).query(Long.class).single();
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long started = System.nanoTime();
        while (!condition.getAsBoolean()) {
            assertTrue(elapsedMillis(started) < 8000, "Condition did not become true");
            Thread.sleep(20);
        }
    }

    private static long elapsedMillis(long start) {
        return Duration.ofNanos(System.nanoTime() - start).toMillis();
    }

    private static long medianResponse(List<Timing> timings) {
        return timings.stream().mapToLong(Timing::responseMs).sorted().skip(timings.size() / 2).findFirst().orElseThrow();
    }

    private record Fixture(String username, ReservationCreateResponse reservation, String paymentKey) {}

    private record Timing(long responseMs, long notificationMs) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeToss {
        @Bean
        @Primary
        TossPaymentClient notificationsTestToss() {
            return mock(TossPaymentClient.class);
        }
    }
}
