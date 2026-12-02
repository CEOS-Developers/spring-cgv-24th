package com.ceos24.cgv.domain.reservation.notification;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "cgv.notification", name = "mode", havingValue = "stream")
class ReservationNotificationStreamConfig {

    @Bean(defaultCandidate = false)
    ThreadPoolTaskScheduler reservationNotificationScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("reservation-stream-");
        return scheduler;
    }

    @Bean
    StreamJobs reservationNotificationStreamJobs(@Qualifier("reservationNotificationScheduler") ThreadPoolTaskScheduler scheduler,
            ReservationNotificationOutboxRelay relay, ReservationNotificationStream stream,
            @Value("${cgv.notification.stream.poll-delay:500ms}") Duration pollDelay,
            @Value("${cgv.notification.stream.consumer-enabled:true}") boolean consumerEnabled) {
        return new StreamJobs(scheduler, relay, stream, pollDelay, consumerEnabled);
    }

    record StreamJobs(ThreadPoolTaskScheduler scheduler, ReservationNotificationOutboxRelay relay,
                      ReservationNotificationStream stream, Duration pollDelay, boolean consumerEnabled) {

        @EventListener(ApplicationReadyEvent.class)
        public void start() {
            scheduler.scheduleWithFixedDelay(relay::publishDue, pollDelay);
            if (consumerEnabled) {
                scheduler.scheduleWithFixedDelay(stream::consume, pollDelay);
            }
        }
    }
}
