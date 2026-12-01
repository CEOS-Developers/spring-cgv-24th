package com.ceos24.spring_cgv.global.outbox;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    // 아직 보내지 않은 메시지를 저장된 순서대로 최대 100건 가져온다.
    List<OutboxEvent> findTop100ByPublishedFalseOrderByIdAsc();
}
