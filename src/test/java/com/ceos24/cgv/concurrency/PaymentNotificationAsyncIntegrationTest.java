package com.ceos24.cgv.concurrency;

import com.ceos24.cgv.domain.concession.entity.Item;
import com.ceos24.cgv.domain.concession.entity.Order;
import com.ceos24.cgv.domain.notification.service.NotificationSender;
import com.ceos24.cgv.domain.payment.dto.request.PaymentConfirmRequest;
import com.ceos24.cgv.domain.payment.dto.response.PaymentResponse;
import com.ceos24.cgv.domain.payment.entity.Payment;
import com.ceos24.cgv.domain.payment.enums.PaymentStatus;
import com.ceos24.cgv.domain.payment.service.PaymentFacade;
import com.ceos24.cgv.domain.theater.entity.Theater;
import com.ceos24.cgv.domain.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@TestPropertySource(properties = "notification.latency=2s")
class PaymentNotificationAsyncIntegrationTest extends ConcurrencyTestSupport {

    @Autowired
    private PaymentFacade paymentFacade;
    @MockitoSpyBean
    private NotificationSender notificationSender;

    private User user;

    @Test
    void 결제_승인_응답은_알림_발송을_기다리지_않고_알림은_커밋_후_따로_완료된다() throws Exception {
        Payment payment = readyOrderPayment();
        CompletableFuture<Long> notifiedAt = new CompletableFuture<>();
        doAnswer(invocation -> {
            invocation.callRealMethod();
            notifiedAt.complete(System.nanoTime());
            return null;
        }).when(notificationSender).sendPaymentApproved(any());

        long start = System.nanoTime();
        PaymentResponse response = paymentFacade.confirm(user.getId(), confirmRequest(payment));
        long respondedAt = System.nanoTime();
        long completedAt = notifiedAt.get(10, TimeUnit.SECONDS);

        long responseMillis = TimeUnit.NANOSECONDS.toMillis(respondedAt - start);
        long completionMillis = TimeUnit.NANOSECONDS.toMillis(completedAt - start);
        System.out.printf("[결제 완료 알림] 응답 시간 %dms, 알림 발송 완료까지 %dms%n", responseMillis, completionMillis);

        assertThat(response.status()).isEqualTo(PaymentStatus.DONE);
        assertThat(responseMillis).isLessThan(2_000);
        assertThat(completionMillis).isGreaterThanOrEqualTo(2_000);
    }

    @Test
    void 알림_발송이_실패해도_결제_승인은_유지된다() {
        Payment payment = readyOrderPayment();
        doThrow(new IllegalStateException("알림 서버 장애")).when(notificationSender).sendPaymentApproved(any());

        PaymentResponse response = paymentFacade.confirm(user.getId(), confirmRequest(payment));

        assertThat(response.status()).isEqualTo(PaymentStatus.DONE);
        assertThat(paymentRepository.findById(payment.getId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.DONE);
    }

    private Payment readyOrderPayment() {
        user = saveUser();
        Theater theater = saveTheater();
        Item item = saveItem(5_000);
        saveStock(theater, item, 10);
        Order order = saveOrder(user, theater, item, 2);
        Payment payment = paymentRepository.save(Payment.forOrder(order));
        when(tossPaymentClient.confirm(any(), any(), anyInt(), any()))
                .thenReturn(tossResponse("DONE", payment, payment.getAmount(), 0));
        return payment;
    }

    private PaymentConfirmRequest confirmRequest(Payment payment) {
        return new PaymentConfirmRequest("pk-" + payment.getId(), payment.getTossOrderId(), payment.getAmount());
    }
}
