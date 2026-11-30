package com.ceos24.spring_cgv.global.outbox;

import com.ceos24.spring_cgv.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "outbox_event")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxEvent extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    // RabbitMQ로 보낼 때 쓸 routing key (예: order.completed)
    @Column(name = "routing_key", length = 100, nullable = false)
    private String routingKey;

    // 메시지 본문(JSON). 발행할 때 그대로 바이트로 보낸다.
    @Column(name = "payload", columnDefinition = "TEXT", nullable = false)
    private String payload;

    // 브로커에 전송했는지 여부. Relay가 false인 행만 골라 보낸다.
    @Column(name = "published", nullable = false)
    private boolean published;

    public OutboxEvent(String routingKey, String payload) {
        this.routingKey = routingKey;
        this.payload = payload;
    }

    public void markPublished() {
        this.published = true;
    }
}
