package com.ceos.cgv.domain.notification.listener;

import com.ceos.cgv.domain.notification.config.ConditionalOnNotificationDelivery;
import com.ceos.cgv.domain.notification.config.NotificationAsyncConfig;
import com.ceos.cgv.domain.notification.config.NotificationDeliveryMode;
import com.ceos.cgv.domain.notification.sender.NotificationSender;
import com.ceos.cgv.domain.notification.sender.ReservationConfirmedNotification;
import com.ceos.cgv.domain.reservation.event.ReservationConfirmedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 결제 승인 트랜잭션이 커밋된 뒤에 알림 전용 스레드에서 발송한다.
 * 이벤트에 필요한 값이 모두 있으므로 이 스레드는 DB 커넥션을 쓰지 않는다.
 * 재시도는 없다. 서버가 멈추거나 발송이 실패하면 알림은 유실되며, 유실을 막는 방식은 별도 전달 방식이 맡는다.
 * cgv.notification.delivery 가 async 이거나 없을 때만 등록한다. rabbitmq 모드에서는 이 리스너가 없어야 알림이 이중으로 가지 않는다.
 */
@Component
@ConditionalOnNotificationDelivery(NotificationDeliveryMode.ASYNC)
@RequiredArgsConstructor
public class ReservationNotificationAsyncListener {
    private final NotificationSender sender;

    @Async(NotificationAsyncConfig.EXECUTOR_BEAN_NAME)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReservationConfirmed(ReservationConfirmedEvent event) {
        sender.send(new ReservationConfirmedNotification(
                event.reservationId(), event.userId(), event.confirmedAt()));
    }
}
