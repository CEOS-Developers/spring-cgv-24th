package com.ceos24.cgv.concurrency;

import com.ceos24.cgv.domain.concession.entity.Item;
import com.ceos24.cgv.domain.concession.entity.Order;
import com.ceos24.cgv.domain.notification.consumer.PaymentNotificationConsumer;
import com.ceos24.cgv.domain.notification.service.NotificationSender;
import com.ceos24.cgv.domain.payment.dto.request.PaymentConfirmRequest;
import com.ceos24.cgv.domain.payment.entity.Payment;
import com.ceos24.cgv.domain.payment.service.PaymentFacade;
import com.ceos24.cgv.domain.theater.entity.Theater;
import com.ceos24.cgv.domain.user.entity.User;
import com.ceos24.cgv.global.config.RabbitConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentNotificationMessagingIntegrationTest extends ConcurrencyTestSupport {

    private static final int PAYMENTS = 3;

    @Autowired
    private PaymentFacade paymentFacade;
    @Autowired
    private RabbitListenerEndpointRegistry listenerRegistry;
    @Autowired
    private AmqpAdmin amqpAdmin;
    @MockitoSpyBean
    private NotificationSender notificationSender;

    private MessageListenerContainer consumer;

    @BeforeEach
    void setUp() {
        amqpAdmin.purgeQueue(RabbitConfig.PAYMENT_APPROVED_QUEUE, false);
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

    private long queuedMessages() {
        return amqpAdmin.getQueueInfo(RabbitConfig.PAYMENT_APPROVED_QUEUE).getMessageCount();
    }
}
