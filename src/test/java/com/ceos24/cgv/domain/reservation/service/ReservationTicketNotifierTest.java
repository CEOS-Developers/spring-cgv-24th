package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.branch.entity.Branch;
import com.ceos24.cgv.domain.branch.entity.Theater;
import com.ceos24.cgv.domain.branch.entity.TheaterType;
import com.ceos24.cgv.domain.movie.entity.Movie;
import com.ceos24.cgv.domain.payment.dto.PaymentConfirmRequest;
import com.ceos24.cgv.domain.payment.dto.PaymentOrderResponse;
import com.ceos24.cgv.domain.reservation.dto.ReservationResponse;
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
import com.ceos24.cgv.support.TestFixtures;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

// 커밋 뒤에 다른 스레드에서 알림이 나가는지는 실제로 커밋돼야 보인다. 그래서 @Transactional 테스트를 쓰지 않는다.
// 알림 지연을 실제 설정(2초)과 같게 두고, 결제 응답 시간과 알림 완료 시간을 함께 잰다.
@Slf4j
@SpringBootTest(properties = "notification.delay=2s")
@ExtendWith(OutputCaptureExtension.class)
class ReservationTicketNotifierTest {

    private static final Duration DELAY = Duration.ofSeconds(2);

    @Autowired ReservationService reservationService;
    @Autowired ReservationPaymentService reservationPaymentService;
    @Autowired TransactionTemplate transactionTemplate;
    @MockitoBean TossPaymentsClient tossPaymentsClient;
    @MockitoSpyBean NotificationClient notificationClient;

    @PersistenceContext EntityManager em;

    private Long screeningId;
    private Long ownerId;

    @BeforeEach
    void setUp() {
        transactionTemplate.executeWithoutResult(status -> {
            Branch branch = TestFixtures.branch("알림지점");
            em.persist(branch);
            Theater theater = TestFixtures.theater(branch, TheaterType.STANDARD, "1관");
            em.persist(theater);
            Movie movie = TestFixtures.movie("알림영화");
            em.persist(movie);
            Screening screening = TestFixtures.screening(theater, movie, LocalDateTime.now().plusDays(1), 14000);
            em.persist(screening);
            User owner = TestFixtures.user("notifyowner");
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
    void 결제_응답은_알림을_기다리지_않고_알림은_커밋_뒤_알림_스레드에서_끝난다() throws Exception {
        Long id = hold();
        PaymentOrderResponse order = reservationService.createPaymentOrder(id, ownerId);

        CountDownLatch sent = new CountDownLatch(1);
        AtomicReference<String> notifyThread = new AtomicReference<>();
        AtomicReference<ReservationStatus> statusSeenByNotifier = new AtomicReference<>();
        AtomicLong sentAt = new AtomicLong();
        doAnswer(inv -> {
            notifyThread.set(Thread.currentThread().getName());
            statusSeenByNotifier.set(transactionTemplate.execute(s -> em.find(Reservation.class, id).getStatus()));
            inv.callRealMethod();
            sentAt.set(System.nanoTime());
            sent.countDown();
            return null;
        }).when(notificationClient).send(anyLong(), anyString());

        long startedAt = System.nanoTime();
        ReservationResponse response = reservationPaymentService.confirm(id, ownerId, confirmOf(order));
        long respondedAt = System.nanoTime();
        String requestThread = Thread.currentThread().getName();
        assertThat(sent.await(10, TimeUnit.SECONDS)).isTrue();

        long responseMs = TimeUnit.NANOSECONDS.toMillis(respondedAt - startedAt);
        long completedMs = TimeUnit.NANOSECONDS.toMillis(sentAt.get() - startedAt);
        log.info("[측정] 결제 응답 {}ms ({}), 알림 완료 {}ms ({})",
                responseMs, requestThread, completedMs, notifyThread.get());

        assertThat(response.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(responseMs).isLessThan(DELAY.toMillis());
        assertThat(completedMs).isGreaterThanOrEqualTo(DELAY.toMillis());
        assertThat(notifyThread.get()).startsWith("notify-");
        // 커밋 전에 실행됐다면 다른 스레드에서는 아직 PENDING으로 보인다
        assertThat(statusSeenByNotifier.get()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    void 알림이_실패해도_결제는_확정되고_실패는_알림_행과_로그에_남는다(CapturedOutput output) throws Exception {
        Long id = hold();
        PaymentOrderResponse order = reservationService.createPaymentOrder(id, ownerId);
        doThrow(new RuntimeException("알림 API 장애")).when(notificationClient).send(anyLong(), anyString());

        ReservationResponse response = reservationPaymentService.confirm(id, ownerId, confirmOf(order));

        assertThat(response.status()).isEqualTo(ReservationStatus.RESERVED);
        awaitLog(output, "[Async] 비동기 작업 실패");
        assertThat(output.getOut())
                .contains("ReservationTicketNotifier.sendTicket")
                .contains("notificationId=")
                .contains("알림 API 장애");
        ReservationTicketNotification notification = transactionTemplate.execute(s -> em.createQuery(
                        "select n from ReservationTicketNotification n where n.reservation.id = :id",
                        ReservationTicketNotification.class).setParameter("id", id).getSingleResult());
        assertThat(notification.getStatus()).isEqualTo(TicketNotificationStatus.FAILED);
        assertThat(notification.getAttempts()).isEqualTo(1);
        assertThat(notification.getLastError()).contains("알림 API 장애");
    }

    private Long hold() {
        return transactionTemplate.execute(status -> {
            Reservation reservation = TestFixtures.hold(
                    em.find(User.class, ownerId), em.find(Screening.class, screeningId), LocalDateTime.now());
            reservation.addSeat(1, 1, AudienceType.ADULT);
            em.persist(reservation);
            return reservation.getId();
        });
    }

    private PaymentConfirmRequest confirmOf(PaymentOrderResponse order) {
        return new PaymentConfirmRequest("tgen_" + order.orderId(), order.orderId(), order.amount());
    }

    private static void awaitLog(CapturedOutput output, String text) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!output.getOut().contains(text) && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(output.getOut()).contains(text);
    }
}
