package com.ceos24.cgv.domain.reservation.service;

import com.ceos24.cgv.domain.reservation.dto.ReservationTicketConsumerStatus;
import com.ceos24.cgv.domain.reservation.entity.TicketNotificationStatus;
import com.ceos24.cgv.global.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

// 앱은 그대로 두고 소비만 멈춘다. 알림 API 장애 때 재시도로 DLQ를 채우지 않게 멈춰 두고, 복구 뒤 다시 켜면 쌓인 메시지가 처리된다.
// 멈출 때 처리 중이던 메시지는 ack 전이라 큐로 돌아간다.
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "notification.transport", havingValue = "rabbitmq", matchIfMissing = true)
public class ReservationTicketConsumerAdminService {

    private final RabbitListenerEndpointRegistry listenerRegistry;
    private final AmqpAdmin amqpAdmin;
    private final ReservationTicketNotificationService notificationService;

    public ReservationTicketConsumerStatus stop() {
        container().stop();
        return status();
    }

    public ReservationTicketConsumerStatus start() {
        container().start();
        return status();
    }

    public ReservationTicketConsumerStatus status() {
        return new ReservationTicketConsumerStatus(container().isRunning(),
                messageCount(RabbitConfig.RESERVATION_TICKET_QUEUE),
                messageCount(RabbitConfig.RESERVATION_TICKET_DLQ),
                notificationService.countByStatus(TicketNotificationStatus.PENDING),
                notificationService.countByStatus(TicketNotificationStatus.FAILED));
    }

    private MessageListenerContainer container() {
        return listenerRegistry.getListenerContainer(ReservationTicketConsumer.LISTENER_ID);
    }

    private long messageCount(String queue) {
        QueueInformation info = amqpAdmin.getQueueInfo(queue);
        return info == null ? 0 : info.getMessageCount();
    }
}
