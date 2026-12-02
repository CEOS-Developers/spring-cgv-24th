package com.spring_cgv_24th.domain.reservation.messaging;

import com.spring_cgv_24th.domain.reservation.event.ReservationCreatedEvent;
import com.spring_cgv_24th.domain.reservation.service.ReservationService;
import com.spring_cgv_24th.global.config.RabbitMqConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@ConditionalOnProperty(RabbitMqConfig.RESERVATION_EXPIRATION_ENABLED)
public class ReservationExpirationMessaging {

    private final RabbitTemplate template;
    private final ReservationService reservationService;
    private final String waitQueue;

    public ReservationExpirationMessaging(RabbitTemplate template, ReservationService reservationService,
                                          @Qualifier("reservationExpirationWaitQueue") Queue waitQueue) {
        this.template = template;
        this.reservationService = reservationService;
        this.waitQueue = waitQueue.getName();
    }

    // Producer: 예매가 커밋되면 대기 큐에 넣는다.
    @Async("reservationExpirationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ReservationCreatedEvent event) {
        try {
            template.convertAndSend(waitQueue, event.reservationId());
        } catch (RuntimeException error) {
            // 발행하지 못한 예매는 PaymentReleaseScheduler가 만료시킨다.
            log.warn("예매 만료 메시지 발행 실패 reservationId={}", event.reservationId(), error);
        }
    }

    // Consumer: TTL이 지나 만료 큐로 옮겨진 메시지를 처리한다.
    @RabbitListener(id = "reservationExpirationConsumer", queues = RabbitMqConfig.RESERVATION_EXPIRATION_QUEUE,
            autoStartup = "${cgv.reservation.expiration.consumer-enabled:true}")
    public void consume(Long reservationId) {
        boolean released = reservationService.releaseUnpaidSeats(reservationId);
        log.info("예매 만료 메시지 처리 reservationId={} released={}", reservationId, released);
    }
}
