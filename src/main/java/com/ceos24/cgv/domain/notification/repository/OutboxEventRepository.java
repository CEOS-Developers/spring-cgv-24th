package com.ceos24.cgv.domain.notification.repository;

import com.ceos24.cgv.domain.notification.entity.OutboxEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findTop10ByStatusOrderById(OutboxEvent.Status status);
}
