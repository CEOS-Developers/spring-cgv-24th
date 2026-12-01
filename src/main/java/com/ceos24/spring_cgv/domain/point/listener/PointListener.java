package com.ceos24.spring_cgv.domain.point.listener;

import com.ceos24.spring_cgv.domain.reservation.event.OrderEvent;
import com.ceos24.spring_cgv.global.config.RabbitConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class PointListener {

    @RabbitListener(queues = RabbitConfig.POINT_QUEUE)
    public void handle(OrderEvent event){

        log.info("[포인트] 주문 {} 적립", event.orderId());
    }
}
