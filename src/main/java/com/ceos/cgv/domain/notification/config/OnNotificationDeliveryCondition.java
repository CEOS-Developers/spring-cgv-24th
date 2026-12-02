package com.ceos.cgv.domain.notification.config;

import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** ConditionalOnNotificationDelivery 가 가리키는 방식과 환경에서 읽은 방식을 비교한다. */
final class OnNotificationDeliveryCondition extends SpringBootCondition {
    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
        NotificationDeliveryMode expected = metadata.getAnnotations().get(ConditionalOnNotificationDelivery.class)
                .getEnum("value", NotificationDeliveryMode.class);
        NotificationDeliveryMode actual = NotificationDeliveryMode.resolve(context.getEnvironment());
        ConditionMessage.Builder message = ConditionMessage.forCondition(ConditionalOnNotificationDelivery.class);
        if (actual == expected) {
            return ConditionOutcome.match(message.because("cgv.notification.delivery is " + actual));
        }
        return ConditionOutcome.noMatch(message.because(
                "cgv.notification.delivery is " + actual + " but " + expected + " is required"));
    }
}
