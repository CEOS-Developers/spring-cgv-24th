package com.ceos24.cgv.domain.notification;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:notification;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ReservationNotificationRepositoryTest {
    @Autowired ReservationNotificationRepository repository;

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void repeatedMessageLeavesOneNotification() {
        NotificationEvent event = NotificationEvent.confirmed("order-duplicate");
        repository.saveAndFlush(new ReservationNotification(event));

        assertThatThrownBy(() -> repository.saveAndFlush(new ReservationNotification(event)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(repository.countByEventId(event.eventId())).isEqualTo(1);
    }
}
