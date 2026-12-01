package com.ceos24.cgv.global.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Arrays;
import java.util.concurrent.RejectedExecutionHandler;

@Slf4j
@Configuration
@EnableAsync
@EnableConfigurationProperties(NotificationProperties.class)
public class AsyncConfig implements AsyncConfigurer {

    public static final String NOTIFICATION_EXECUTOR = "notificationExecutor";

    // 알림 전용 풀. 기본 실행기와 나눠, 알림 API가 느려져도 다른 비동기 작업까지 밀리지 않게 한다.
    // 큐를 유한하게 둔다. Boot 기본값(무한)이면 스레드가 core에서 늘지 않고 밀린 작업이 메모리에 끝없이 쌓인다.
    @Bean(name = NOTIFICATION_EXECUTOR)
    public ThreadPoolTaskExecutor notificationExecutor(NotificationProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.corePoolSize());
        executor.setMaxPoolSize(properties.maxPoolSize());
        executor.setQueueCapacity(properties.queueCapacity());
        executor.setThreadNamePrefix("notify-");
        // 기동 시 core 스레드를 미리 만든다. 기본은 첫 작업이 올 때 만들어, 부팅 후 첫 알림이 스레드 생성(측정 약 20ms)만큼 늦는다.
        executor.setPrestartAllCoreThreads(true);
        // 결제 요청의 traceId를 알림 스레드로 옮긴다. 없으면 알림 실패 로그를 어느 결제에서 났는지 찾을 수 없다.
        executor.setTaskDecorator(new ContextPropagatingTaskDecorator());
        executor.setRejectedExecutionHandler(discardWithLog());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }

    // 예외를 던지면 안 된다. 커밋 후 리스너에서 난 예외는 결제 확정 요청으로 올라가, 이미 확정된 결제를
    // "결과 모름"으로 응답하게 된다. 요청 스레드가 대신 실행하는 CallerRuns도 결제 응답을 알림 시간만큼 늦춘다.
    // 알림이 빠져도 예매는 확정됐고 내 예매에서 볼 수 있다.
    private static RejectedExecutionHandler discardWithLog() {
        return (task, pool) -> log.error("[Async] 알림 풀이 가득 차 작업을 버림 active={} queued={}",
                pool.getActiveCount(), pool.getQueue().size());
    }

    // 반환값이 없는 @Async의 예외는 호출자에게 돌아가지 않는다. 기본 처리기는 메서드 이름만 남겨, 어느 예매의 알림인지 알 수 없다.
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (e, method, params) -> log.error("[Async] 비동기 작업 실패 method={} params={}",
                method.getDeclaringClass().getSimpleName() + "." + method.getName(), Arrays.toString(params), e);
    }
}
