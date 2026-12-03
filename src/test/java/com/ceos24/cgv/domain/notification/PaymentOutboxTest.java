package com.ceos24.cgv.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ceos24.cgv.domain.member.Role;
import com.ceos24.cgv.domain.member.entity.Member;
import com.ceos24.cgv.domain.member.repository.MemberRepository;
import com.ceos24.cgv.domain.notification.entity.OutboxEvent;
import com.ceos24.cgv.domain.notification.repository.OutboxEventRepository;
import com.ceos24.cgv.domain.notification.stream.OutboxRelay;
import com.ceos24.cgv.domain.notification.stream.PaymentNotificationPublisher;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
class PaymentOutboxTest {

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

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private OutboxRelay relay;

    @MockitoBean
    private PaymentNotificationPublisher publisher;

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
        outboxEventRepository.deleteAll();
        paymentRepository.deleteAll();
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        menuRepository.deleteAll();
        storeRepository.deleteAll();
        theaterRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    @DisplayName("결제가 완료되면 outbox에 PENDING이 한 건 남고, 아직 발행하지 않는다")
    void savePendingWithPayment() {
        Payment payment = createPayment();

        paymentTransactionService.completeApprovedPayment(approved(payment));
        paymentTransactionService.completeApprovedPayment(approved(payment));

        assertThat(outboxEventRepository.findAll())
                .extracting(OutboxEvent::getPaymentId, OutboxEvent::getStatus)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(payment.getId(), OutboxEvent.Status.PENDING));
        verify(publisher, never()).publish(any());
    }

    @Test
    @DisplayName("결제 트랜잭션이 롤백되면 outbox도 함께 롤백된다")
    void rollbackTogether() {
        Payment payment = createPayment();

        transactionTemplate.executeWithoutResult(status -> {
            paymentTransactionService.completeApprovedPayment(approved(payment));
            status.setRollbackOnly();
        });

        assertThat(outboxEventRepository.count()).isZero();
        assertThat(paymentRepository.findById(payment.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.READY);
    }

    @Test
    @DisplayName("발행에 실패하면 PENDING으로 남고, 다음 시도에 성공하면 PUBLISHED가 된다")
    void retryUntilPublished() {
        Payment payment = createPayment();
        paymentTransactionService.completeApprovedPayment(approved(payment));
        doThrow(new IllegalStateException("Redis 장애 재현")).when(publisher).publish(any());

        assertThatThrownBy(() -> relay.relay()).isInstanceOf(IllegalStateException.class);
        assertThat(outboxEventRepository.findAll().get(0).getStatus()).isEqualTo(OutboxEvent.Status.PENDING);

        doNothing().when(publisher).publish(any());
        relay.relay();
        relay.relay();

        assertThat(outboxEventRepository.findAll().get(0).getStatus()).isEqualTo(OutboxEvent.Status.PUBLISHED);
        verify(publisher, times(2)).publish(any());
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
}
