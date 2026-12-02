package com.ceos.cgv.domain.notification.config;

import com.ceos.cgv.domain.notification.delivery.NotificationDeliveryService;
import com.ceos.cgv.domain.notification.listener.ReservationNotificationAsyncListener;
import com.ceos.cgv.domain.notification.messaging.NotificationTopology;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationConsumer;
import com.ceos.cgv.domain.notification.messaging.ReservationNotificationPublisher;
import com.ceos.cgv.domain.notification.outbox.NotificationOutboxWriter;
import com.ceos.cgv.domain.notification.outbox.relay.NotificationOutboxRelay;
import com.ceos.cgv.domain.notification.outbox.relay.NotificationOutboxRelayScheduler;
import com.ceos.cgv.support.DatabaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.HealthContributor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * delivery 속성이 없는 기본 실행은 브로커 없이 그대로 동작해야 한다.
 * spring-boot-starter-amqp 가 classpath 에 있어도 컨슈머, 발행자, 토폴로지, 헬스 체크가 생기지 않고
 * 브로커 연결도 시도하지 않는다.
 */
@SpringBootTest
class NotificationDeliveryModeIntegrationTest extends DatabaseIntegrationTest {
    @Autowired ApplicationContext context;
    @Autowired NotificationProperties properties;
    @Autowired RabbitListenerEndpointRegistry registry;
    @Autowired CachingConnectionFactory connectionFactory;

    @Test
    void 기본_모드는_async_이고_async_리스너만_등록된다() {
        assertThat(properties.delivery()).isEqualTo(NotificationDeliveryMode.ASYNC);
        assertThat(context.getBeanNamesForType(ReservationNotificationAsyncListener.class)).hasSize(1);
        assertThat(context.getBeanNamesForType(ReservationNotificationConsumer.class)).isEmpty();
        assertThat(context.getBeanNamesForType(ReservationNotificationPublisher.class)).isEmpty();
        assertThat(context.getBeanNamesForType(NotificationTopology.class)).isEmpty();
        assertThat(context.getBeanNamesForType(NotificationOutboxWriter.class)).isEmpty();
        assertThat(context.getBeanNamesForType(NotificationOutboxRelay.class)).isEmpty();
        assertThat(context.getBeanNamesForType(NotificationOutboxRelayScheduler.class)).isEmpty();
        assertThat(context.getBeanNamesForType(NotificationDeliveryService.class)).isEmpty();
        assertThat(context.getBeanNamesForType(MessageRecoverer.class)).isEmpty();
    }

    @Test
    void async_모드에서는_리스너_컨테이너와_rabbit_헬스_체크가_없고_브로커에_연결하지_않는다() {
        assertThat(registry.getListenerContainers()).isEmpty();
        assertThat(context.getBeansOfType(HealthContributor.class)).doesNotContainKey("rabbitHealthContributor");
        // 열린 연결이 없으면 localPort 가 0 이다.
        assertThat(connectionFactory.getCacheProperties()).containsEntry("localPort", "0");
    }
}
