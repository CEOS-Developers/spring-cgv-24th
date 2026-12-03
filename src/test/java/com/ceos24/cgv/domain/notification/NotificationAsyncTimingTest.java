package com.ceos24.cgv.domain.notification;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;

class NotificationAsyncTimingTest {
    @Configuration
    @EnableAsync
    static class Config {
        @Bean("notificationExecutor")
        Executor notificationExecutor() {
            ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
            executor.setCorePoolSize(1);
            executor.initialize();
            return executor;
        }

        @Bean
        NotificationWriter writer() {
            return mock(NotificationWriter.class);
        }

        @Bean
        AsyncNotificationWorker worker(NotificationWriter writer) {
            return new AsyncNotificationWorker(writer);
        }
    }

    @Test
    void asyncReturnsBeforeSlowNotificationFinishes() throws Exception {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(Config.class)) {
            NotificationWriter writer = context.getBean(NotificationWriter.class);
            CountDownLatch completed = new CountDownLatch(2);
            doAnswer(invocation -> {
                Thread.sleep(500);
                completed.countDown();
                return null;
            }).when(writer).write(org.mockito.ArgumentMatchers.any());

            NotificationEvent event = NotificationEvent.confirmed("order-timing");
            long syncStart = System.nanoTime();
            writer.write(event);
            long syncMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - syncStart);

            long asyncStart = System.nanoTime();
            context.getBean(AsyncNotificationWorker.class).deliver(event);
            long responseMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - asyncStart);
            assertThat(completed.await(2, TimeUnit.SECONDS)).isTrue();
            long completionMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - asyncStart);

            System.out.printf("TIMING syncResponseMs=%d asyncResponseMs=%d asyncCompletionMs=%d%n",
                    syncMs, responseMs, completionMs);
            assertThat(syncMs).isGreaterThanOrEqualTo(450);
            assertThat(responseMs).isLessThan(syncMs);
            assertThat(completionMs).isGreaterThanOrEqualTo(450);
        }
    }
}
