package com.ceos24.spring_cgv.domain.notification.listener;

import com.ceos24.spring_cgv.domain.reservation.event.OrderEvent;
import com.ceos24.spring_cgv.global.config.RabbitConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class NotificationListener {

    @RabbitListener(queues = RabbitConfig.NOTIFICATION_QUEUE)
    public void handle(OrderEvent event,
                       @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey){

        log.info("[알림] {} 주문 {}", routingKey, event.orderId());

        // 알림 발송 로직
    }

    // 정상적으로 끝나면 -> 스프링이 ack을 보냄
    // 예외를 던지면 -> 재시도 -> 그래도 실패하면 reject -> order.dlx -> notification.dql
}
