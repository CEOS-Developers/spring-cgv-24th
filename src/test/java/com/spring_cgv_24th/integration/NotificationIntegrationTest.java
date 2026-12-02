package com.spring_cgv_24th.integration;

import static com.spring_cgv_24th.domain.notification.messaging.RabbitNotifications.CONSUMER_ID;
import static com.spring_cgv_24th.global.config.RabbitMqConfig.NOTIFICATION_QUEUE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import com.spring_cgv_24th.domain.member.enums.MemberRole;
import com.spring_cgv_24th.domain.notification.event.NotificationEvent;
import com.spring_cgv_24th.domain.notification.service.NotificationService;
import com.spring_cgv_24th.domain.payment.gateway.PaymentGateway;
import com.spring_cgv_24th.domain.store.dto.StoreOrderReqDTO;
import com.spring_cgv_24th.domain.store.dto.StoreOrderResDTO;
import com.spring_cgv_24th.domain.store.service.StoreService;
import com.spring_cgv_24th.global.jwt.JwtProvider;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class NotificationIntegrationTest {

    @Nested
    class Synchronous extends TimingScenario {

        // 비교를 위해 @Async 작업을 요청 스레드에서 실행한다.
        @TestBean(name = "notificationExecutor", methodName = "callerThreadExecutor")
        private Executor executor;

        static Executor callerThreadExecutor() {
            return new SyncTaskExecutor();
        }

        @Test
        void synchronousPaymentWaitsForNotification() throws Exception {
            measure("sync");
        }
    }

    @Nested
    class Asynchronous extends TimingScenario {

        @Test
        void asynchronousPaymentAndNotificationTimes() throws Exception {
            measure("async");
        }

        @Test
        void confirmationReturnsBeforeTheBlockedNotificationCanBeSaved() throws Exception {
            var order = placeOrder();
            var started = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var workerThread = new CompletableFuture<String>();
            doAnswer(invocation -> {
                workerThread.complete(Thread.currentThread().getName());
                started.countDown();
                assertThat(release.await(10, TimeUnit.SECONDS)).isTrue();
                return invocation.callRealMethod();
            }).when(notifications).process(paymentEvent(order));

            try {
                confirm(order);
                assertThat(started.await(10, TimeUnit.SECONDS)).isTrue();
                assertThat(workerThread.get()).startsWith("notification-");
                assertThat(notificationCount(paymentEvent(order))).isZero();
            } finally {
                release.countDown();
            }
            await("비동기 알림 저장", () -> notificationCount(paymentEvent(order)) == 1);
        }
    }

    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = {"cgv.notification.enabled=true", "cgv.notification.processing-delay=1s"})
    abstract static class TimingScenario extends PaymentFixture {

        @MockitoSpyBean NotificationService notifications;

        void measure(String mode) throws Exception {
            record Sample(long httpMs, long notificationMs) { }
            Map<String, Long> completionTimes = new ConcurrentHashMap<>();
            doAnswer(invocation -> {
                NotificationEvent event = invocation.getArgument(0);
                Object result = invocation.callRealMethod();
                completionTimes.put(event.eventId(), System.nanoTime());
                return result;
            }).when(notifications).process(any(NotificationEvent.class));

            var samples = new ArrayList<Sample>();
            for (int i = 0; i <= 5; i++) {
                var order = placeOrder();
                NotificationEvent event = paymentEvent(order);
                Confirmation confirmation = confirm(order);
                if ("sync".equals(mode)) {
                    assertThat(notificationCount(event)).isEqualTo(1);
                }
                await("알림 작업 완료 " + event.eventId(), () -> completionTimes.containsKey(event.eventId()));
                long finished = completionTimes.get(event.eventId());
                assertThat(notificationCount(event)).isEqualTo(1);

                if (i > 0) {
                    var sample = new Sample(confirmation.responseMs(),
                            Duration.ofNanos(finished - confirmation.started()).toMillis());
                    samples.add(sample);
                    System.out.printf("notification timing mode=%s sample=%d httpMs=%d notificationMs=%d%n",
                            mode, i, sample.httpMs(), sample.notificationMs());
                }
            }
            var byHttpTime = samples.stream().sorted(Comparator.comparingLong(Sample::httpMs)).toList();
            var byNotificationTime = samples.stream().sorted(Comparator.comparingLong(Sample::notificationMs)).toList();
            System.out.printf("notification summary mode=%s n=%d httpMedianMs=%d httpP95Ms=%d "
                            + "notificationMedianMs=%d notificationP95Ms=%d%n", mode, samples.size(),
                    byHttpTime.get(2).httpMs(), byHttpTime.getLast().httpMs(),
                    byNotificationTime.get(2).notificationMs(), byNotificationTime.getLast().notificationMs());
        }
    }

    @Nested
    @EnabledIfEnvironmentVariable(named = "CGV_TEST_RABBITMQ", matches = "true")
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
            "cgv.notification.enabled=true",
            "cgv.notification.mode=rabbitmq",
            "cgv.notification.consumer-enabled=false",
            "spring.rabbitmq.publisher-confirm-type=correlated",
            "spring.rabbitmq.publisher-returns=true",
            "spring.rabbitmq.template.mandatory=true",
            "spring.rabbitmq.listener.simple.default-requeue-rejected=false"
    })
    class RabbitMq extends PaymentFixture {

        @Autowired private RabbitAdmin admin;
        @Autowired private RabbitListenerEndpointRegistry listeners;

        @BeforeEach
        void prepareQueue() {
            assertThat(consumer().isRunning()).isFalse();
            admin.initialize();
            admin.purgeQueue(NOTIFICATION_QUEUE);
        }

        @Test
        void paymentWaitsInQueueWhileConsumerIsStopped() throws Exception {
            var order = placeOrder();
            var event = paymentEvent(order);

            confirm(order);
            assertWaitingInQueue(event);

            consumer().start();
            await("매점 결제 알림 저장", () -> notificationCount(event) == 1);
            consumer().stop();
            assertThat(readyMessages()).isZero();
            System.out.printf("notification consumer=start eventId=%s ready=%d rows=%d%n",
                    event.eventId(), readyMessages(), notificationCount(event));
        }

        private void assertWaitingInQueue(NotificationEvent event) throws InterruptedException {
            await("Consumer 중단 중 RabbitMQ 메시지 대기", () -> readyMessages() == 1);
            assertThat(notificationCount(event)).isZero();
            System.out.printf("notification consumer=stop eventId=%s ready=%d rows=%d%n",
                    event.eventId(), readyMessages(), notificationCount(event));
        }

        private MessageListenerContainer consumer() {
            return Objects.requireNonNull(listeners.getListenerContainer(CONSUMER_ID));
        }

        private long readyMessages() {
            return Objects.requireNonNull(admin.getQueueInfo(NOTIFICATION_QUEUE)).getMessageCount();
        }

        @AfterEach
        void finishRabbitScenario() {
            consumer().stop();
            admin.purgeQueue(NOTIFICATION_QUEUE);
        }
    }

    abstract static class PaymentFixture {

        @Autowired JdbcTemplate jdbc;
        @Autowired Clock clock;
        @Autowired private StoreService storeService;
        @Autowired private JwtProvider jwtProvider;
        @MockitoBean private PaymentGateway gateway;
        @LocalServerPort private int port;

        long memberId;
        long theaterId;
        private long productId;
        private HttpClient client;

        @BeforeEach
        void setUpPaymentFixture() {
            client = HttpClient.newHttpClient();
            memberId = insert("insert into member (email, name, password_hash, role) values (?, '알림 회원', 'unused', 'USER')",
                    UUID.randomUUID() + "@notification.test");
            theaterId = insert("insert into theater (name, address) values ('알림 영화관', '테스트')");
            productId = insert("insert into product (name, price) values ('팝콘', 5000)");
            jdbc.update("insert into theater_stock (theater_id, product_id, quantity, updated_at) "
                    + "values (?, ?, 20, CURRENT_TIMESTAMP)", theaterId, productId);
        }

        StoreOrderResDTO placeOrder() {
            var item = new StoreOrderReqDTO.OrderItemDTO(productId, 1);
            return storeService.createOrder(theaterId, memberId, new StoreOrderReqDTO.CreateOrderDTO(List.of(item)));
        }

        Confirmation confirm(StoreOrderResDTO order) throws Exception {
            String paymentKey = UUID.randomUUID().toString();
            when(gateway.confirm(eq(paymentKey), eq(order.paymentOrderId()), eq(order.totalPrice()), anyString()))
                    .thenReturn(new PaymentGateway.Result(paymentKey, order.paymentOrderId(), "DONE", "KRW",
                            order.totalPrice(), order.totalPrice(), "카드", OffsetDateTime.now(clock)));

            var request = HttpRequest.newBuilder(URI.create(
                            "http://127.0.0.1:" + port + "/api/payments/STORE_ORDER/" + order.orderId() + "/confirm"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + jwtProvider.createAccessToken(memberId, MemberRole.USER))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("""
                            {"paymentKey":"%s","paymentOrderId":"%s","amount":%d}
                            """.formatted(paymentKey, order.paymentOrderId(), order.totalPrice())))
                    .build();

            long started = System.nanoTime();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            long received = System.nanoTime();

            assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200);
            assertThat(response.body()).contains("\"status\":\"COMPLETED\"");
            return new Confirmation(started, received);
        }

        NotificationEvent paymentEvent(StoreOrderResDTO order) {
            return new NotificationEvent(NotificationEvent.Type.STORE_PAYMENT_COMPLETED, memberId, order.orderId());
        }

        int notificationCount(NotificationEvent event) {
            return jdbc.queryForObject("select count(*) from notification where event_id = ?", Integer.class, event.eventId());
        }

        long insert(String sql, Object... parameters) {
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

        void await(String description, BooleanSupplier condition) throws InterruptedException {
            long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
            while (!condition.getAsBoolean()) {
                assertThat(System.nanoTime()).as(description).isLessThan(deadline);
                Thread.sleep(20);
            }
        }

        @AfterEach
        void cleanUpPaymentFixture() {
            client.close();
            jdbc.update("delete from notification where member_id = ?", memberId);
            jdbc.update("""
                    delete from payment where target_type = 'STORE_ORDER'
                    and target_id in (select store_order_id from store_order where theater_id = ?)
                    """, theaterId);
            jdbc.update("delete from store_order_item where product_id = ?", productId);
            jdbc.update("delete from store_order where theater_id = ?", theaterId);
            jdbc.update("delete from theater_stock where theater_id = ?", theaterId);
            jdbc.update("delete from product where product_id = ?", productId);
            jdbc.update("delete from theater where theater_id = ?", theaterId);
            jdbc.update("delete from member where member_id = ?", memberId);
        }

        record Confirmation(long started, long received) {
            long responseMs() {
                return Duration.ofNanos(received - started).toMillis();
            }
        }
    }
}
