package com.ceos24.cgv.global.config;

import com.ceos24.cgv.global.logging.MdcTaskDecorator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Arrays;
import java.util.concurrent.ThreadPoolExecutor;

@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

	public static final String NOTIFICATION_EXECUTOR = "notificationExecutor";

	// 발송은 대부분 외부 응답 대기라 코어 수보다 조금 넉넉히 두고, 큐가 가득 차면 요청 스레드가 직접 처리해 알림을 버리지 않는다
	@Bean(name = NOTIFICATION_EXECUTOR)
	public ThreadPoolTaskExecutor notificationExecutor(MdcTaskDecorator mdcTaskDecorator) {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(2);
		executor.setMaxPoolSize(4);
		executor.setQueueCapacity(100);
		executor.setThreadNamePrefix("notification-");
		executor.setTaskDecorator(mdcTaskDecorator);
		executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
		executor.setWaitForTasksToCompleteOnShutdown(true);
		executor.setAwaitTerminationSeconds(30);
		return executor;
	}

	// 반환값이 없는 @Async 메서드의 예외는 호출자에게 전달되지 않으므로 여기서 기록한다
	@Override
	public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
		return (e, method, params) -> log.error("비동기 작업 실패 method={} params={}", method.getName(),
				Arrays.toString(params), e);
	}
}
