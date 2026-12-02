package com.ceos.cgv.domain.notification.outbox;

import com.ceos.cgv.domain.notification.support.BrokerlessRabbitmqSettings;
import com.ceos.cgv.domain.payment.dto.response.PaymentOperationResponse;
import com.ceos.cgv.domain.payment.dto.response.PaymentOrderResponse;
import com.ceos.cgv.domain.payment.enums.PaymentOperationStatus;
import com.ceos.cgv.domain.payment.gateway.GatewayPayment;
import com.ceos.cgv.domain.payment.support.PaymentIntegrationFixture;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/**
 * 실제 결제 승인 흐름에서 outbox 행이 예매 확정과 한 몸으로 저장되는지 확인한다. 브로커는 필요 없다.
 * 릴레이 스케줄러를 꺼서 행이 PENDING 상태로 남은 모습을 그대로 본다.
 */
@SpringBootTest(properties = {
        "cgv.notification.delivery=rabbitmq",
        "cgv.notification.consumer.enabled=false",
        "cgv.notification.outbox.relay-enabled=false",
        "cgv.notification.simulated-delay=0ms"
})
@BrokerlessRabbitmqSettings
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class NotificationOutboxPaymentFlowIntegrationTest extends PaymentIntegrationFixture {
    @Test
    void 결제_승인이_커밋되면_예매_확정과_함께_outbox가_PENDING으로_한_행_저장된다() {
        PaymentOrderResponse order = order(1, 2);

        assertThat(approve(order).status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);

        assertThat(reservationStatus(order)).isEqualTo("RESERVED");
        assertThat(jdbc.queryForList("SELECT status FROM notification_outbox WHERE reservation_id=?",
                String.class, order.reservationId())).containsExactly("PENDING");
    }

    @Test
    void 예매_확정_직후_승인_트랜잭션이_롤백되면_outbox_행도_함께_롤백되고_재처리로_정확히_한_행이_남는다() {
        PaymentOrderResponse order = order(1, 2);
        GatewayPayment payment = done(order);
        // 예매 확정과 이벤트 저장까지 마친 뒤 DB 장애로 트랜잭션이 롤백되는 상황을 만든다. 두 번째 호출부터는 정상이다.
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new DataAccessResourceFailureException("simulated database outage");
        }).doCallRealMethod().when(reservationPayments).confirmPayment(order.reservationId(), USER_ID));

        PaymentOperationResponse unknown = approve(order);

        assertThat(unknown.status()).isEqualTo(PaymentOperationStatus.UNKNOWN);
        assertThat(reservationStatus(order)).isEqualTo("PAYMENT_PENDING");
        assertThat(outboxRows(order)).as("롤백된 승인 트랜잭션의 이벤트는 남지 않는다").isEmpty();

        when(gateway.getPayment(payment.paymentKey())).thenReturn(payment);
        assertThat(service.reconcile(USER_ID, unknown.operationId()).status()).isEqualTo(PaymentOperationStatus.SUCCEEDED);

        assertThat(reservationStatus(order)).isEqualTo("RESERVED");
        assertThat(outboxRows(order)).containsExactly("PENDING");
    }

    private java.util.List<String> outboxRows(PaymentOrderResponse order) {
        return jdbc.queryForList("SELECT status FROM notification_outbox WHERE reservation_id=?",
                String.class, order.reservationId());
    }
}
