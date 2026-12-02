package com.ceos.cgv.domain.notification.messaging;

/**
 * 발행 실패의 성격. outbox 릴레이가 다시 시도할지, 포기할지를 이 값으로 가른다.
 */
public enum NotificationPublishFailure {
    /**
     * 브로커 쪽 사정으로 지금은 보낼 수 없다. 연결 실패, confirm 타임아웃, 응답을 기다리다 인터럽트, nack(브로커 내부 오류,
     * 큐 가득 참, confirm 을 받기 전에 채널이 닫힘).
     * 브로커가 돌아오면 같은 행이 그대로 나갈 수 있으므로 상한이 있는 백오프로 계속 다시 시도하고 FAILED 로 만들지 않는다.
     */
    BROKER_UNAVAILABLE,
    /**
     * 다시 시도해도 같은 결과일 가능성이 큰 실패. 라우팅 실패로 돌아온 메시지(바인딩 누락 같은 설정 문제), 변환할 수 없는 payload.
     * 시도 횟수가 최대치에 이르면 FAILED 로 두고 사람이 원인을 고친다. 분류하지 못한 실패도 무한히 조용히 반복하지 않도록 여기에 둔다.
     */
    PERMANENT;

    public static NotificationPublishFailure classify(RuntimeException exception) {
        return exception instanceof NotificationPublishException publish ? publish.getFailure() : PERMANENT;
    }
}
