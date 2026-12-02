package com.cgvclone.cgv.domain.payment;

import com.cgvclone.cgv.domain.purchase.PurchaseStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class CancellationLog {

    @Async("cancellationLogExecutor")
    public void write(String requestId, String orderId, PurchaseStatus status) {
        log.atInfo().addKeyValue("event", "payment.order.cancelled")
                .addKeyValue("requestId", requestId).addKeyValue("orderId", orderId)
                .addKeyValue("status", status).log("Pending order cancellation committed");
    }
}
