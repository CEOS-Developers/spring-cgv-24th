package com.ceos24.cgv.domain.notification.service;

import com.ceos24.cgv.domain.notification.event.PaymentCompletedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 실제 메일 서버 대신 지연만 재현하는 발송기. */
@Slf4j
@Component
public class MailSender {

    private final long delayMs;

    public MailSender(@Value("${notification.mail.delay-ms:3000}") long delayMs) {
        this.delayMs = delayMs;
    }

    public void sendPaymentCompleted(PaymentCompletedEvent event) {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("메일 발송이 중단되었습니다.", e);
        }
        // 이메일 주소는 개인정보라 로그에 남기지 않는다
        log.info("mail_sent paymentId={} memberId={}", event.paymentId(), event.memberId());
    }
}
