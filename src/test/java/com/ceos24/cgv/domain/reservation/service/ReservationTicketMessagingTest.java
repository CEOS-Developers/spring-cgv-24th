package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.branch.entity.Branch;
import com.ceos24.cgv.domain.branch.entity.Theater;
import com.ceos24.cgv.domain.branch.entity.TheaterType;
import com.ceos24.cgv.domain.movie.entity.Movie;
import com.ceos24.cgv.domain.payment.dto.PaymentConfirmRequest;
import com.ceos24.cgv.domain.payment.dto.PaymentOrderResponse;
import com.ceos24.cgv.domain.reservation.dto.ReservationResponse;
import com.ceos24.cgv.domain.reservation.dto.ReservationTicketConsumerStatus;
import com.ceos24.cgv.domain.reservation.dto.ReservationTicketMessage;
import com.ceos24.cgv.domain.reservation.entity.AudienceType;
import com.ceos24.cgv.domain.reservation.entity.Reservation;
import com.ceos24.cgv.domain.reservation.entity.ReservationStatus;
import com.ceos24.cgv.domain.reservation.entity.ReservationTicketNotification;
import com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus;
import com.ceos24.cgv.domain.screening.entity.Screening;
import com.ceos24.cgv.domain.user.entity.User;
import com.ceos24.cgv.global.client.NotificationClient;
import com.ceos24.cgv.global.client.TossConfirmResult.Approved;
import com.ceos24.cgv.global.client.TossPaymentsClient;
import com.ceos24.cgv.global.config.RabbitConfig;
import com.ceos24.cgv.support.RabbitMqContainerConfig;
import com.ceos24.cgv.support.TestFixtures;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.ConnectException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// 발행 → 큐 → 소비 → ack, 소비자를 멈춘 동안 쌓인 메시지, 재시도 후 DLQ를 실제 RabbitMQ에서 본다.
// 커밋 뒤에 발행되므로 @Transactional 테스트를 쓰지 않는다. DB는 H2로 충분하다(잠금을 보지 않는다).
@SpringBootTest(properties = "notification.transport=rabbitmq")
@Import(RabbitMqContainerConfig.class)
class ReservationTicketMessagingTest {

    @Autowired ReservationService reservationService;
    @Autowired ReservationPaymentService reservationPaymentService;
    @Autowired ReservationTicketConsumerAdminService consumerAdminService;
    @Autowired AmqpAdmin amqpAdmin;
    @Autowired RabbitTemplate rabbitTemplate;
    @Autowired TransactionTemplate transactionTemplate;
    @MockitoBean TossPaymentsClient tossPaymentsClient;
    @MockitoSpyBean NotificationClient notificationClient;
    @MockitoSpyBean ReservationTicketPublisher ticketPublisher;
    @Autowired ReservationTicketRelay ticketRelay;
    @Autowired ApplicationEventPublisher eventPublisher;

    @PersistenceContext EntityManager em;

    private Long screeningId;
    private Long ownerId;

    @BeforeEach
    void setUp() {
        transactionTemplate.executeWithoutResult(status -> {
            Branch branch = TestFixtures.branch("메시징지점");
            em.persist(branch);
            Theater theater = TestFixtures.theater(branch, TheaterType.STANDARD, "1관");
            em.persist(theater);
            Movie movie = TestFixtures.movie("메시징영화");
            em.persist(movie);
            Screening screening = TestFixtures.screening(theater, movie, LocalDateTime.now().plusDays(1), 14000);
            em.persist(screening);
            User owner = TestFixtures.user("mqowner");
            em.persist(owner);

            screeningId = screening.getId();
            ownerId = owner.getId();
        });
        given(tossPaymentsClient.confirm(anyString(), anyString(), anyInt())).willAnswer(inv ->
                new Approved(TestFixtures.approvedToss(inv.getArgument(0), inv.getArgument(1),
                        inv.<Integer>getArgument(2), OffsetDateTime.now())));
    }

    @AfterEach
    void tearDown() {
        consumerAdminService.start();
        amqpAdmin.purgeQueue(RabbitConfig.RESERVATION_TICKET_QUEUE, false);
        amqpAdmin.purgeQueue(RabbitConfig.RESERVATION_TICKET_DLQ, false);
        transactionTemplate.executeWithoutResult(status -> {
            em.createQuery("delete from Payment").executeUpdate();
            em.createQuery("delete from ReservationSeat").executeUpdate();
            em.createQuery("delete from ReservationTicketNotification").executeUpdate();
            em.createQuery("delete from Reservation").executeUpdate();
            em.createQuery("delete from Screening").executeUpdate();
            em.createQuery("delete from Theater").executeUpdate();
            em.createQuery("delete from Branch").executeUpdate();
            em.createQuery("delete from Movie").executeUpdate();
            em.createQuery("delete from User").executeUpdate();
        });
    }

    @Test
    void 확정된_예매는_메시지로_발행되고_소비자_스레드가_알림을_보낸다() {
        List<String> consumerThreads = new CopyOnWriteArrayList<>();
        doAnswer(inv -> {
            consumerThreads.add(Thread.currentThread().getName());
            return inv.callRealMethod();
        }).when(notificationClient).send(anyLong(), anyString());

        ReservationResponse response = confirm(hold(1));

        assertThat(response.status()).isEqualTo(ReservationStatus.RESERVED);
        verify(notificationClient, timeout(5_000)).send(eq(ownerId), anyString());
        assertThat(consumerThreads).allMatch(name -> name.startsWith(ReservationTicketConsumer.LISTENER_ID));
        await(() -> consumerAdminService.status().readyMessages() == 0);
    }

    @Test
    void 소비자를_멈춘_동안_발행된_메시지는_큐에_남았다가_재시작하면_모두_처리된다() {
        consumerAdminService.stop();

        for (int col = 1; col <= 3; col++) {
            assertThat(confirm(hold(col)).status()).isEqualTo(ReservationStatus.RESERVED);
        }

        // 결제는 소비자와 무관하게 확정되고, 알림은 브로커에 남아 기다린다
        await(() -> consumerAdminService.status().readyMessages() == 3);
        verify(notificationClient, never()).send(anyLong(), anyString());

        ReservationTicketConsumerStatus restarted = consumerAdminService.start();

        assertThat(restarted.running()).isTrue();
        verify(notificationClient, timeout(10_000).times(3)).send(eq(ownerId), anyString());
        await(() -> consumerAdminService.status().readyMessages() == 0);
    }

    @Test
    void 알림이_계속_실패하면_재시도_후_DLQ로_옮겨지고_결제_확정은_그대로다() {
        doThrow(new RuntimeException("알림 API 장애")).when(notificationClient).send(anyLong(), anyString());

        ReservationResponse response = confirm(hold(1));

        assertThat(response.status()).isEqualTo(ReservationStatus.RESERVED);
        // 처음 1번 + 재시도 2번
        verify(notificationClient, timeout(10_000).times(3)).send(anyLong(), anyString());
        await(() -> consumerAdminService.status().deadLetterMessages() == 1);
        assertThat(consumerAdminService.status().readyMessages()).isZero();
        // DLQ를 열지 않아도 어떤 예매의 알림이 왜 실패했는지 DB에 남는다
        ReservationTicketNotification notification = notificationOf(response.id());
        assertThat(notification.getStatus()).isEqualTo(TicketNotificationStatus.FAILED);
        assertThat(notification.getAttempts()).isEqualTo(3);
        assertThat(notification.getLastError()).contains("알림 API 장애");
        assertThat(consumerAdminService.status().failedNotifications()).isEqualTo(1);
    }

    // 브로커 재배달, 즉시 발행과 릴레이가 겹친 경우를 흉내 낸다. 소비자 2개가 같은 알림을 동시에 꺼낸다.
    @Test
    void 같은_메시지가_다섯_번_와도_알림은_한_번만_보내고_행은_SENT로_남는다() {
        consumerAdminService.stop();
        Long reservationId = confirm(hold(1)).id();
        Long notificationId = notificationOf(reservationId).getId();
        await(() -> consumerAdminService.status().readyMessages() == 1);
        for (int i = 0; i < 4; i++) {
            rabbitTemplate.convertAndSend(RabbitConfig.NOTIFICATION_EXCHANGE, RabbitConfig.RESERVATION_CONFIRMED_KEY,
                    new ReservationTicketMessage(notificationId));
        }
        await(() -> consumerAdminService.status().readyMessages() == 5);

        consumerAdminService.start();

        await(() -> consumerAdminService.status().readyMessages() == 0);
        verify(notificationClient, after(2_000).times(1)).send(eq(ownerId), anyString());
        ReservationTicketNotification notification = notificationOf(reservationId);
        assertThat(notification.getStatus()).isEqualTo(TicketNotificationStatus.SENT);
        assertThat(notification.getAttempts()).isEqualTo(1);
        assertThat(notification.getSentAt()).isNotNull();
        assertThat(consumerAdminService.status().deadLetterMessages()).isZero();
    }

    private ReservationResponse confirm(Long reservationId) {
        PaymentOrderResponse order = reservationService.createPaymentOrder(reservationId, ownerId);
        return reservationPaymentService.confirm(reservationId, ownerId,
                new PaymentConfirmRequest("tgen_" + order.orderId(), order.orderId(), order.amount()));
    }

    // 커밋 직후 브로커가 죽어 있던 경우. 과제 3까지는 알림이 사라졌다.
    @Test
    void 커밋_직후_발행이_실패해도_알림_행이_남아_릴레이가_다시_보낸다() {
        doThrow(new AmqpConnectException(new ConnectException("broker down")))
                .doCallRealMethod()
                .when(ticketPublisher).send(anyLong());

        Long reservationId = confirm(hold(1)).id();

        verify(ticketPublisher, timeout(5_000)).send(anyLong());
        await(() -> notificationOf(reservationId).getStatus() == TicketNotificationStatus.PENDING
                && consumerAdminService.status().pendingNotifications() == 1);
        verify(notificationClient, never()).send(anyLong(), anyString());

        int relayed = ticketRelay.relayPendingCreatedBefore(LocalDateTime.now().plusSeconds(1));

        assertThat(relayed).isEqualTo(1);
        verify(notificationClient, timeout(5_000)).send(eq(ownerId), anyString());
        await(() -> notificationOf(reservationId).getStatus() == TicketNotificationStatus.SENT);
    }

    // 확정이 롤백되면 알림 행도 함께 사라지고, 커밋 후 리스너가 돌지 않아 메시지도 없다.
    @Test
    void 확정이_롤백되면_알림_행도_메시지도_남지_않는다() {
        Long reservationId = hold(1);

        transactionTemplate.executeWithoutResult(status -> {
            Reservation reservation = em.find(Reservation.class, reservationId);
            ReservationTicketNotification notification = ReservationTicketNotification.forConfirmed(reservation);
            em.persist(notification);
            eventPublisher.publishEvent(new ReservationTicketMessage(notification.getId()));
            status.setRollbackOnly();
        });

        verify(ticketPublisher, after(1_000).never()).send(anyLong());
        Long count = transactionTemplate.execute(s -> em.createQuery(
                "select count(n) from ReservationTicketNotification n", Long.class).getSingleResult());
        assertThat(count).isZero();
        assertThat(ticketRelay.relayPendingCreatedBefore(LocalDateTime.now().plusSeconds(1))).isZero();
    }

    private ReservationTicketNotification notificationOf(Long reservationId) {
        return transactionTemplate.execute(s -> em.createQuery(
                        "select n from ReservationTicketNotification n where n.reservation.id = :id",
                        ReservationTicketNotification.class).setParameter("id", reservationId).getSingleResult());
    }

    private Long hold(int col) {
        return transactionTemplate.execute(status -> {
            Reservation reservation = TestFixtures.hold(
                    em.find(User.class, ownerId), em.find(Screening.class, screeningId), LocalDateTime.now());
            reservation.addSeat(1, col, AudienceType.ADULT);
            em.persist(reservation);
            return reservation.getId();
        });
    }

    private static void await(BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("10초 안에 조건이 맞지 않았다");
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }
}
