package com.ceos24.cgv.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.ceos24.cgv.domain.member.Role;
import com.ceos24.cgv.domain.member.entity.Member;
import com.ceos24.cgv.domain.member.repository.MemberRepository;
import com.ceos24.cgv.domain.notification.service.MailSender;
import com.ceos24.cgv.domain.order.entity.Order;
import com.ceos24.cgv.domain.order.entity.OrderItem;
import com.ceos24.cgv.domain.order.repository.OrderItemRepository;
import com.ceos24.cgv.domain.order.repository.OrderRepository;
import com.ceos24.cgv.domain.payment.dto.TossPaymentResponse;
import com.ceos24.cgv.domain.payment.entity.Payment;
import com.ceos24.cgv.domain.payment.entity.PaymentStatus;
import com.ceos24.cgv.domain.payment.repository.PaymentRepository;
import com.ceos24.cgv.domain.payment.service.PaymentTransactionService;
import com.ceos24.cgv.domain.store.entity.Menu;
import com.ceos24.cgv.domain.store.entity.Store;
import com.ceos24.cgv.domain.store.repository.MenuRepository;
import com.ceos24.cgv.domain.store.repository.StoreRepository;
import com.ceos24.cgv.domain.theater.entity.Theater;
import com.ceos24.cgv.domain.theater.repository.TheaterRepository;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = "notification.mail.delay-ms=3000")
class PaymentNotificationTest {

    @Autowired
    private PaymentTransactionService paymentTransactionService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private TheaterRepository theaterRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private MenuRepository menuRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @MockitoSpyBean
    private MailSender mailSender;

    @MockitoSpyBean(name = "mailExecutor")
    private ThreadPoolTaskExecutor mailExecutor;

    private Member member;
    private Store store;
    private Menu menu;

    @BeforeEach
    void setUp() {
        member = memberRepository.save(Member.builder()
                .name("알림테스터")
                .email("notification@cgv.com")
                .loginId("notification_user")
                .password("password1234!")
                .role(Role.USER)
                .build());
        Theater theater = theaterRepository.save(new Theater("CGV 신촌", "서울시 서대문구"));
        store = storeRepository.save(new Store(theater, "신촌 매점"));
        menu = menuRepository.save(new Menu("카라멜팝콘", 7000L));
    }

    @AfterEach
    void tearDown() {
        paymentRepository.deleteAll();
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        menuRepository.deleteAll();
        storeRepository.deleteAll();
        theaterRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    @DisplayName("동기 발송과 비동기 발송의 응답 시간, 발송 완료 시간을 비교한다")
    void compareSyncAndAsync() throws Exception {
        measure("warmup");

        // 적용 전: 풀에 넘기지 않고 호출 스레드에서 바로 실행하도록 바꿔 동기 처리를 재현한다
        doAnswer(invocation -> {
                    Callable<?> task = invocation.getArgument(0);
                    task.call();
                    return CompletableFuture.completedFuture(null);
                })
                .when(mailExecutor)
                .submit(any(Callable.class));
        for (int i = 1; i <= 3; i++) {
            Result sync = measure("sync-" + i);
            assertThat(sync.mailThread()).doesNotStartWith("mail-");
            assertThat(sync.responseMs()).isGreaterThanOrEqualTo(3000);
        }

        reset(mailExecutor);
        for (int i = 1; i <= 3; i++) {
            Result async = measure("async-" + i);
            assertThat(async.mailThread()).startsWith("mail-");
            assertThat(async.responseMs()).isLessThan(3000);
        }
    }

    @Test
    @DisplayName("결제 트랜잭션이 롤백되면 메일을 보내지 않는다")
    void noMailWhenRolledBack() {
        Payment payment = createPayment();

        transactionTemplate.executeWithoutResult(status -> {
            paymentTransactionService.completeApprovedPayment(approved(payment));
            status.setRollbackOnly();
        });

        verify(mailSender, after(500).never()).sendPaymentCompleted(any());
    }

    @Test
    @DisplayName("메일 발송이 실패해도 결제는 완료 상태로 남는다")
    void paymentStaysDoneWhenMailFails() {
        doThrow(new IllegalStateException("메일 서버 장애 재현"))
                .when(mailSender)
                .sendPaymentCompleted(any());
        Payment payment = createPayment();

        paymentTransactionService.completeApprovedPayment(approved(payment));

        verify(mailSender, timeout(2000)).sendPaymentCompleted(any());
        assertThat(paymentRepository.findById(payment.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.DONE);
    }

    private Result measure(String label) throws Exception {
        CountDownLatch sent = new CountDownLatch(1);
        AtomicReference<String> mailThread = new AtomicReference<>();
        doAnswer(invocation -> {
                    mailThread.set(Thread.currentThread().getName());
                    invocation.callRealMethod();
                    sent.countDown();
                    return null;
                })
                .when(mailSender)
                .sendPaymentCompleted(any());
        Payment payment = createPayment();

        long start = System.nanoTime();
        paymentTransactionService.completeApprovedPayment(approved(payment));
        long responseMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertThat(sent.await(10, TimeUnit.SECONDS)).isTrue();
        long completedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

        System.out.printf(
                "MEASURE %s responseMs=%d completedMs=%d thread=%s%n",
                label, responseMs, completedMs, mailThread.get());
        return new Result(responseMs, mailThread.get());
    }

    private Payment createPayment() {
        Order order = orderRepository.save(Order.create(member, store, List.of(OrderItem.create(menu, 1L))));
        return paymentRepository.save(
                Payment.createReady(order, "order-" + UUID.randomUUID(), order.getTotalPrice()));
    }

    private TossPaymentResponse approved(Payment payment) {
        return new TossPaymentResponse(
                "key-" + payment.getOrderId(),
                payment.getOrderId(),
                "DONE",
                "카드",
                payment.getTotalAmount(),
                payment.getTotalAmount(),
                null);
    }

    private record Result(long responseMs, String mailThread) {}
}
