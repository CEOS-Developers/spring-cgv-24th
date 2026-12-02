package com.ceos.cgv.domain.notification.listener;

import com.ceos.cgv.domain.notification.support.NotificationTimingFixture;
import com.ceos.cgv.domain.payment.dto.response.PaymentOrderResponse;
import com.ceos.cgv.domain.payment.enums.PaymentOperationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.convention.TestBean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 비동기 분리 전의 응답 시간을 재는 기준선이다.
 * 알림 전용 실행기만 호출 스레드에서 바로 실행하는 실행기로 바꾸고 나머지는 비동기 테스트와 같게 둔다.
 */
@SpringBootTest(properties = "cgv.notification.simulated-delay=1500ms")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ReservationNotificationSyncBaselineIntegrationTest extends NotificationTimingFixture {
    @TestBean(name = "notificationTaskExecutor", methodName = "synchronousExecutor")
    TaskExecutor notificationTaskExecutor;

    static TaskExecutor synchronousExecutor() {
        return new SyncTaskExecutor();
    }

    @Test
    void 알림을_같은_스레드에서_보내면_결제_응답이_발송_지연만큼_늦어진다() throws Exception {
        PaymentOrderResponse order = order(1, 2);

        NotificationTiming timing = approveAndMeasure(order);
        printTiming("sync", timing);

        assertThat(timing.response().status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);
        assertThat(reservationStatus(order)).isEqualTo("RESERVED");
        assertThat(timing.sentBeforeReturn()).isTrue();
        assertThat(timing.responseMs()).isGreaterThanOrEqualTo(SIMULATED_DELAY.toMillis());
        assertThat(timing.sendThread()).doesNotStartWith("notification-");
    }
}
