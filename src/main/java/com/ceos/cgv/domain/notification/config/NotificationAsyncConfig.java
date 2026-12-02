package com.ceos.cgv.domain.notification.config;

import com.ceos.cgv.domain.reservation.event.ReservationConfirmedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.lang.reflect.Method;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 예매 확정 알림을 결제 응답 스레드 밖에서 보내는 스레드 풀.
 * 알림 전용 풀은 이름으로만 선택하고 getAsyncExecutor는 재정의하지 않는다.
 * AsyncConfigurer는 설정 클래스가 아니라 별도 빈으로 둔다. spring.task.execution.mode=force에서
 * Spring Boot가 AsyncConfigurer 빈을 감싸 바꾸기 때문에 설정 클래스가 구현하면 @Bean 메서드가 깨진다.
 */
@Slf4j
@Configuration
@EnableAsync
public class NotificationAsyncConfig {
    public static final String EXECUTOR_BEAN_NAME = "notificationTaskExecutor";

    @Bean(EXECUTOR_BEAN_NAME)
    public ThreadPoolTaskExecutor notificationTaskExecutor(NotificationProperties properties) {
        NotificationProperties.Async async = properties.async();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(async.corePoolSize());
        executor.setMaxPoolSize(async.maxPoolSize());
        executor.setQueueCapacity(async.queueCapacity());
        executor.setThreadNamePrefix("notification-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationMillis(async.awaitTermination().toMillis());
        executor.setRejectedExecutionHandler(NotificationAsyncConfig::dropAndLog);
        return executor;
    }

    @Bean
    public AsyncConfigurer notificationAsyncConfigurer() {
        return new AsyncConfigurer() {
            @Override
            public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
                return NotificationAsyncConfig::logFailure;
            }
        };
    }

    /**
     * 풀과 대기열이 가득 차면 작업을 버린다.
     * CallerRunsPolicy는 결제 응답 스레드가 느린 알림 발송을 대신 실행하게 되어 비동기 분리의 목적을 없앤다.
     * 메모리 위의 큐는 어차피 유실될 수 있으므로 거절된 알림의 내구성은 이 모드에서 다루지 않는다.
     */
    private static void dropAndLog(Runnable task, ThreadPoolExecutor executor) {
        log.atWarn()
                .addKeyValue("event", "notification_rejected")
                .addKeyValue("poolSize", executor.getPoolSize())
                .addKeyValue("activeCount", executor.getActiveCount())
                .addKeyValue("queueSize", executor.getQueue().size())
                .log("Notification task rejected because the executor is saturated");
    }

    private static void logFailure(Throwable exception, Method method, Object... arguments) {
        var entry = log.atError()
                .addKeyValue("event", "notification_failed")
                .addKeyValue("method", method.getName())
                .addKeyValue("exception", exception.getClass().getName());
        for (Object argument : arguments) {
            if (argument instanceof ReservationConfirmedEvent confirmed) {
                entry = entry.addKeyValue("reservationId", confirmed.reservationId());
            }
        }
        // 예외 메시지에 개인정보가 섞일 수 있어 클래스 이름만 남기고 스택은 출력하지 않는다.
        entry.log("Notification send failed and will not be retried");
    }
}
