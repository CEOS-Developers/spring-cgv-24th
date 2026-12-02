package com.ceos.cgv.domain.notification.support;

import com.ceos.cgv.domain.notification.sender.NotificationSender;
import com.ceos.cgv.domain.payment.dto.response.PaymentOperationResponse;
import com.ceos.cgv.domain.payment.dto.response.PaymentOrderResponse;
import com.ceos.cgv.domain.payment.support.PaymentIntegrationFixture;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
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

    /**
     * 알림 발송을 래치로 막아 둔다. 발송 시간에 기대지 않고 "응답이 발송을 기다리지 않는다"를 확인하기 위한 것이다.
     * 막힌 발송이 테스트가 풀어 주기 전에 대기 시간(BLOCK_LIMIT)이 끝나 풀렸다면, 응답이 발송을 기다렸다는 뜻이다.
     */
    protected BlockedSend blockSender() {
        BlockedSend blocked = new BlockedSend();
        doAnswer(invocation -> {
            blocked.block();
            return null;
        }).when(sender).send(any());
        return blocked;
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

    /** 래치로 막힌 발송 하나의 상태. */
    protected static final class BlockedSend {
        private static final Duration BLOCK_LIMIT = Duration.ofSeconds(10);

        private final CountDownLatch entered = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final CountDownLatch finished = new CountDownLatch(1);
        private final AtomicBoolean releasedByTimeout = new AtomicBoolean();

        private void block() throws InterruptedException {
            entered.countDown();
            try {
                if (!release.await(BLOCK_LIMIT.toMillis(), TimeUnit.MILLISECONDS)) {
                    releasedByTimeout.set(true);
                }
            } finally {
                finished.countDown();
            }
        }

        /** 발송이 시작되어 래치에서 기다리는 상태가 될 때까지 기다린다. */
        public boolean awaitEntered(Duration timeout) throws InterruptedException {
            return entered.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }

        /** 발송이 끝났는가. 테스트가 release 하기 전에는 끝날 수 없다. */
        public boolean isFinished() {
            return finished.getCount() == 0;
        }

        /** 테스트가 풀어 주지 않았는데 대기 시간이 끝나서 풀렸는가. 응답이 발송을 기다렸다면 true 가 된다. */
        public boolean wasReleasedByTimeout() {
            return releasedByTimeout.get();
        }

        public void release() {
            release.countDown();
        }

        public boolean awaitFinished(Duration timeout) throws InterruptedException {
            return finished.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }
    }
}
