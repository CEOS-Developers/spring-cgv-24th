package com.ceos.cgv.domain.notification.support;

import com.ceos.cgv.domain.notification.sender.NotificationSender;
import com.ceos.cgv.domain.payment.dto.response.PaymentOperationResponse;
import com.ceos.cgv.domain.payment.dto.response.PaymentOrderResponse;
import com.ceos.cgv.domain.payment.support.PaymentIntegrationFixture;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/**
 * 실제 결제 승인 흐름으로 응답 시간과 알림 발송 완료 시각을 함께 잰다.
 * 실제 SimulatedNotificationSender를 spy로 감싸 발송이 끝난 시각과 스레드만 기록한다.
 */
public abstract class NotificationTimingFixture extends PaymentIntegrationFixture {
    protected static final Duration SIMULATED_DELAY = Duration.ofMillis(1500);

    @MockitoSpyBean protected NotificationSender sender;

    protected NotificationTiming approveAndMeasure(PaymentOrderResponse order) throws InterruptedException {
        CountDownLatch sent = new CountDownLatch(1);
        AtomicLong completedNanos = new AtomicLong();
        AtomicReference<String> sendThread = new AtomicReference<>();
        doAnswer(invocation -> {
            try {
                return invocation.callRealMethod();
            } finally {
                completedNanos.set(System.nanoTime());
                sendThread.set(Thread.currentThread().getName());
                sent.countDown();
            }
        }).when(sender).send(any());

        long startedNanos = System.nanoTime();
        PaymentOperationResponse response = approve(order);
        long returnedNanos = System.nanoTime();
        boolean sentBeforeReturn = sent.getCount() == 0;
        assertThat(sent.await(15, TimeUnit.SECONDS)).as("notification must be sent eventually").isTrue();
        return new NotificationTiming(response, millis(returnedNanos - startedNanos),
                millis(completedNanos.get() - startedNanos), sendThread.get(), sentBeforeReturn);
    }

    protected static void printTiming(String mode, NotificationTiming timing) {
        System.out.printf("[notification-timing] mode=%s responseMs=%d notificationCompletedMs=%d thread=%s%n",
                mode, timing.responseMs(), timing.notificationCompletedMs(), timing.sendThread());
    }

    private static long millis(long nanos) {
        return TimeUnit.NANOSECONDS.toMillis(nanos);
    }

    protected record NotificationTiming(PaymentOperationResponse response, long responseMs,
                                        long notificationCompletedMs, String sendThread,
                                        boolean sentBeforeReturn) {
    }
}
