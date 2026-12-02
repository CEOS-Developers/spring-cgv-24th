package com.ceos24.cgv.global.config;

import java.util.Map;
import java.util.concurrent.Executor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Slf4j
@EnableAsync
@Configuration
public class AsyncConfig implements AsyncConfigurer {

    public static final String MAIL_EXECUTOR = "mailExecutor";

    /** 메일 발송 전용 풀. 값은 로컬 실험용 초기값이다. */
    @Bean(name = MAIL_EXECUTOR)
    public ThreadPoolTaskExecutor mailExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        // 큐가 가득 찬 뒤에야 core보다 많은 스레드가 만들어진다
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("mail-");
        // 결제는 이미 커밋됐으므로, 풀이 가득 차도 요청을 실패시키지 않고 기록만 남긴다
        executor.setRejectedExecutionHandler((task, pool) -> log.error(
                "mail_task_rejected active={} queued={}", pool.getActiveCount(), pool.getQueue().size()));
        // 요청 스레드의 traceId를 비동기 스레드 로그에도 남긴다
        executor.setTaskDecorator(task -> {
            Map<String, String> context = MDC.getCopyOfContextMap();
            return () -> {
                if (context != null) {
                    MDC.setContextMap(context);
                }
                try {
                    task.run();
                } finally {
                    MDC.clear();
                }
            };
        });
        // 종료할 때 남은 작업을 최대 10초 기다린다
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }

    /** 반환값이 void인 @Async 메서드의 예외는 호출자에게 전달되지 않아 여기서 처리한다. */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (Throwable ex, java.lang.reflect.Method method, Object... params) ->
                log.error("async_task_failed method={}", method.getName(), ex);
    }

    @Override
    public Executor getAsyncExecutor() {
        return mailExecutor();
    }
}
