package com.ceos24.cgv.global.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

	public static final String NOTIFICATION_EXCHANGE = "cgv.notification";
	public static final String PAYMENT_APPROVED_QUEUE = "notification.payment-approved";
	public static final String PAYMENT_APPROVED_ROUTING_KEY = "payment.approved";

	@Bean
	public DirectExchange notificationExchange() {
		return new DirectExchange(NOTIFICATION_EXCHANGE);
	}

	// 브로커가 재시작돼도 처리 전 메시지가 남도록 durable로 선언한다. RabbitTemplate은 기본으로 persistent 메시지를 보낸다
	@Bean
	public Queue paymentApprovedQueue() {
		return QueueBuilder.durable(PAYMENT_APPROVED_QUEUE).build();
	}

	@Bean
	public Binding paymentApprovedBinding(Queue paymentApprovedQueue, DirectExchange notificationExchange) {
		return BindingBuilder.bind(paymentApprovedQueue).to(notificationExchange).with(PAYMENT_APPROVED_ROUTING_KEY);
	}

	@Bean
	public MessageConverter messageConverter() {
		return new JacksonJsonMessageConverter();
	}
}
