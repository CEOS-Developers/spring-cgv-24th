package com.ceos24.cgv.concurrency;

import com.ceos24.cgv.domain.concession.entity.Item;
import com.ceos24.cgv.domain.concession.entity.Order;
import com.ceos24.cgv.domain.notification.consumer.PaymentNotificationConsumer;
import com.ceos24.cgv.domain.notification.service.NotificationSender;
import com.ceos24.cgv.domain.payment.dto.request.PaymentConfirmRequest;
import com.ceos24.cgv.domain.payment.entity.Payment;
import com.ceos24.cgv.domain.payment.event.PaymentApprovedEvent;
import com.ceos24.cgv.domain.payment.service.PaymentFacade;
import com.ceos24.cgv.domain.theater.entity.Theater;
import com.ceos24.cgv.domain.user.entity.User;
import com.ceos24.cgv.global.config.RabbitConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentNotificationMessagingIntegrationTest extends ConcurrencyTestSupport {

    private static final int PAYMENTS = 3;
    private static final int DELIVERIES = 3;
    private static final int MAX_ATTEMPTS = 3;

    @Autowired
    private PaymentFacade paymentFacade;
    @Autowired
    private RabbitListenerEndpointRegistry listenerRegistry;
    @Autowired
    private AmqpAdmin amqpAdmin;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @MockitoSpyBean
    private NotificationSender notificationSender;

    private MessageListenerContainer consumer;

    @BeforeEach
    void setUp() {
        amqpAdmin.purgeQueue(RabbitConfig.PAYMENT_APPROVED_QUEUE, false);
        amqpAdmin.purgeQueue(RabbitConfig.PAYMENT_APPROVED_DEAD_LETTER_QUEUE, false);
        consumer = listenerRegistry.getListenerContainer(PaymentNotificationConsumer.LISTENER_ID);
    }

    @AfterEach
    void stopConsumer() {
        consumer.stop();
    }

    @Test
    void Consumer가_멈춘_동안_발행된_메시지는_큐에_남았다가_다시_시작하면_처리된다() {
        User user = saveUser();
        Theater theater = saveTheater();
        Item item = saveItem(5_000);
        saveStock(theater, item, 10);
        when(tossPaymentClient.confirm(any(), any(), anyInt(), any())).thenAnswer(invocation -> {
            String tossOrderId = invocation.getArgument(1);
            Payment payment = paymentRepository.findByTossOrderId(tossOrderId).orElseThrow();
            return tossResponse("DONE", payment, payment.getAmount(), 0);
        });

        for (int i = 0; i < PAYMENTS; i++) {
            Order order = saveOrder(user, theater, item, 1);
            Payment payment = paymentRepository.save(Payment.forOrder(order));
            paymentFacade.confirm(user.getId(), new PaymentConfirmRequest("pk-" + payment.getId(), payment.getTossOrderId(),
                    payment.getAmount()));
        }

        await().atMost(Duration.ofSeconds(5)).until(() -> queuedMessages() == PAYMENTS);
        System.out.printf("[Consumer 중지] 결제 승인 %d건, 큐 대기 메시지 %d건%n", PAYMENTS, queuedMessages());
        verify(notificationSender, never()).sendPaymentApproved(any());

        consumer.start();

        verify(notificationSender, timeout(5_000).times(PAYMENTS)).sendPaymentApproved(any());
        await().atMost(Duration.ofSeconds(5)).until(() -> queuedMessages() == 0);
        System.out.printf("[Consumer 재시작] 알림 발송 %d건, 큐 대기 메시지 %d건%n", PAYMENTS, queuedMessages());
        assertThat(queuedMessages()).isZero();
    }

    @Test
    void 같은_메시지가_여러_번_전달돼도_알림은_한_번만_발송된다() {
        PaymentApprovedEvent event = new PaymentApprovedEvent(1_000L, 1L, null, 1L, 10_000);
        consumer.start();

        for (int i = 0; i < DELIVERIES; i++) {
            publish(event);
        }

        verify(notificationSender, after(2_000).times(1)).sendPaymentApproved(any());
        long histories = notificationHistoryRepository.countByPaymentId(event.paymentId());
        System.out.printf("[중복 전달] 같은 메시지 %d회 전달, 알림 발송 1회, 처리 기록 %d건, 큐 대기 %d건%n", DELIVERIES, histories,
                queuedMessages());
        assertThat(histories).isEqualTo(1);
        assertThat(queuedMessages()).isZero();
    }

    @Test
    void 알림_발송이_계속_실패하면_재시도_후_DLQ로_옮겨지고_처리_기록은_남지_않는다() {
        PaymentApprovedEvent event = new PaymentApprovedEvent(2_000L, 1L, null, 1L, 10_000);
        doThrow(new IllegalStateException("알림 서버 장애")).when(notificationSender).sendPaymentApproved(any());
        consumer.start();

        publish(event);

        verify(notificationSender, timeout(10_000).times(MAX_ATTEMPTS)).sendPaymentApproved(any());
        await().atMost(Duration.ofSeconds(5)).until(() -> deadLetters() == 1);
        long histories = notificationHistoryRepository.countByPaymentId(event.paymentId());
        System.out.printf("[발송 실패] 시도 %d회, DLQ %d건, 원본 큐 대기 %d건, 처리 기록 %d건%n", MAX_ATTEMPTS, deadLetters(),
                queuedMessages(), histories);
        assertThat(queuedMessages()).isZero();
        assertThat(histories).isZero();
    }

    private void publish(PaymentApprovedEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfig.NOTIFICATION_EXCHANGE, RabbitConfig.PAYMENT_APPROVED_ROUTING_KEY, event);
    }

    private long queuedMessages() {
        return amqpAdmin.getQueueInfo(RabbitConfig.PAYMENT_APPROVED_QUEUE).getMessageCount();
    }

    private long deadLetters() {
        return amqpAdmin.getQueueInfo(RabbitConfig.PAYMENT_APPROVED_DEAD_LETTER_QUEUE).getMessageCount();
    }
}
