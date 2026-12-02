package com.ceos.cgv.domain.notification.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({NotificationProperties.class, NotificationRabbitProperties.class,
        NotificationOutboxProperties.class})
public class NotificationConfig {
}
