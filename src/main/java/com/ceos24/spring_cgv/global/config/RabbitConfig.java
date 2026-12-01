package com.ceos24.spring_cgv.global.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "order.exchange";
    public static final String NOTIFICATION_QUEUE = "notification.queue";
    public static final String POINT_QUEUE = "point.queue";

    public static final String DLX = "order.dlx";
    public static final String NOTIFICATION_DLQ = "notification.dlq";

    // Exchange
    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(EXCHANGE);
    }

    // Queue
    @Bean
    public Queue notificationQueue(){
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .quorum()                                  // x-queue-type: quorum
                .deadLetterExchange(DLX)                   // x-dead-letter-exchange
                .deadLetterRoutingKey("notification") // x-dead-letter-routing-key
                .build();
    }

    @Bean
    public Queue pointQueue(){
        return QueueBuilder.durable(POINT_QUEUE)
                .quorum()
                .build();
    }

    // Binding
    @Bean
    public Binding notificationBinding(){
        return BindingBuilder.bind(notificationQueue())
                .to(orderExchange())
                .with("order.*");
    }

    @Bean
    public Binding pointBinding(){
        return BindingBuilder.bind(pointQueue())
                .to(orderExchange())
                .with("order.completed");
    }

    // DLX(Dead Letter Exchange), DLQ(Dead Letter Queue)
    @Bean
    public DirectExchange deadLetterExchange(){
        return new DirectExchange(DLX);
    }

    @Bean
    public Queue notificationDlq(){
        return QueueBuilder.durable(NOTIFICATION_DLQ)
                .quorum()
                .build();
    }

    @Bean
    public Binding notificationDlqBinding(){
        return BindingBuilder.bind(notificationDlq())
                .to(deadLetterExchange())
                .with("notification");
    }

    // 객체 <-> JSON 변환
    @Bean
    public MessageConverter messageConverter(){
        return new JacksonJsonMessageConverter();
    }
}
