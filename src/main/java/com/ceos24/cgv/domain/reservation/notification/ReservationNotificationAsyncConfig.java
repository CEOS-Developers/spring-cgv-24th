package com.ceos24.cgv.domain.reservation.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Arrays;

@Slf4j
@EnableAsync
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "cgv.notification", name = "mode", havingValue = "async", matchIfMissing = true)
class ReservationNotificationAsyncConfig {

    @Bean(defaultCandidate = false)
    ThreadPoolTaskExecutor reservationNotificationExecutor(
            @Value("${cgv.notification.pool.core-size:2}") int coreSize,
            @Value("${cgv.notification.pool.max-size:4}") int maxSize,
            @Value("${cgv.notification.pool.queue-capacity:16}") int queueCapacity) {
        var executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("reservation-notification-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(5);
        return executor;
    }

    @Bean
    AsyncConfigurer reservationNotificationAsyncConfigurer() {
        return new AsyncConfigurer() {
            @Override
            public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
                return (exception, method, arguments) -> log.error("Async reservation notification failed method={} arguments={}",
                        method.getName(), Arrays.toString(arguments), exception);
            }
        };
    }
}
