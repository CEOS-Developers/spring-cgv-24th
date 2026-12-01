package com.ceos24.cgv.global.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class AsyncConfigTest {

    // 거절이 예외로 나가면 커밋 후 리스너를 거쳐 결제 확정 요청까지 올라간다. 버리고 끝나야 한다.
    @Test
    void 풀과_큐가_가득_차면_예외_없이_작업을_버린다() throws Exception {
        ThreadPoolTaskExecutor executor = new AsyncConfig()
                .notificationExecutor(new NotificationProperties(Duration.ZERO, 1, 1, 1));
        executor.initialize();
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean discardedRan = new AtomicBoolean();
        try {
            executor.execute(() -> await(release));   // 스레드 1개 점유
            executor.execute(() -> await(release));   // 큐 1칸 점유

            assertThatCode(() -> executor.execute(() -> discardedRan.set(true))).doesNotThrowAnyException();

            release.countDown();
            executor.getThreadPoolExecutor().shutdown();
            assertThat(executor.getThreadPoolExecutor().awaitTermination(5, TimeUnit.SECONDS)).isTrue();
            assertThat(discardedRan).isFalse();
        } finally {
            release.countDown();
            executor.shutdown();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
