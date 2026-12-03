package com.ceos24.cgv.domain.notification;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RabbitNotificationConsumerTest {
    private final NotificationWriter writer = mock(NotificationWriter.class);
    private final ReservationNotificationRepository repository =
            mock(ReservationNotificationRepository.class);
    private final RabbitNotificationConsumer consumer =
            new RabbitNotificationConsumer(writer, repository);

    @Test
    void duplicateDatabaseKeyIsAcknowledged() {
        doThrow(new DataIntegrityViolationException("duplicate"))
                .when(writer).write(any());
        given(repository.existsByEventId("order-1:CONFIRMED")).willReturn(true);

        consumer.consume("order-1");

        verify(writer).write(NotificationEvent.confirmed("order-1"));
    }

    @Test
    void otherFailureEscapesForRetryAndDeadLetter() {
        doThrow(new IllegalStateException("failed")).when(writer).write(any());

        assertThatThrownBy(() -> consumer.consume("order-1"))
                .isInstanceOf(IllegalStateException.class);
    }
}
