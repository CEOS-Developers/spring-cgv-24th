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
	public static final String NOTIFICATION_DEAD_LETTER_EXCHANGE = "cgv.notification.dlx";
	public static final String PAYMENT_APPROVED_DEAD_LETTER_QUEUE = "notification.payment-approved.dlq";

	@Bean
	public DirectExchange notificationExchange() {
		return new DirectExchange(NOTIFICATION_EXCHANGE);
	}

	// 브로커가 재시작돼도 처리 전 메시지가 남도록 durable로 선언한다. RabbitTemplate은 기본으로 persistent 메시지를 보낸다.
	// 재시도를 모두 실패해 거절된 메시지는 DLQ로 옮겨 원인 확인 후 다시 처리할 수 있게 남긴다
	@Bean
	public Queue paymentApprovedQueue() {
		return QueueBuilder.durable(PAYMENT_APPROVED_QUEUE)
				.deadLetterExchange(NOTIFICATION_DEAD_LETTER_EXCHANGE)
				.deadLetterRoutingKey(PAYMENT_APPROVED_ROUTING_KEY)
				.build();
	}

	@Bean
	public Binding paymentApprovedBinding(Queue paymentApprovedQueue, DirectExchange notificationExchange) {
		return BindingBuilder.bind(paymentApprovedQueue).to(notificationExchange).with(PAYMENT_APPROVED_ROUTING_KEY);
	}

	@Bean
	public DirectExchange notificationDeadLetterExchange() {
		return new DirectExchange(NOTIFICATION_DEAD_LETTER_EXCHANGE);
	}

	@Bean
	public Queue paymentApprovedDeadLetterQueue() {
		return QueueBuilder.durable(PAYMENT_APPROVED_DEAD_LETTER_QUEUE).build();
	}

	@Bean
	public Binding paymentApprovedDeadLetterBinding(Queue paymentApprovedDeadLetterQueue,
			DirectExchange notificationDeadLetterExchange) {
		return BindingBuilder.bind(paymentApprovedDeadLetterQueue).to(notificationDeadLetterExchange)
				.with(PAYMENT_APPROVED_ROUTING_KEY);
	}

	@Bean
	public MessageConverter messageConverter() {
		return new JacksonJsonMessageConverter();
	}
}
