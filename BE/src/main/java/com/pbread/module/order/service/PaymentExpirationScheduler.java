package com.pbread.module.order.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentExpirationScheduler {

    private final PaymentService paymentService;

    @Scheduled(fixedDelayString = "${app.payos.expiry-sweep-ms}")
    public void sweepExpiredQrPayments() {
        int count = paymentService.sweepExpiredAttempts();
        if (count > 0) {
            log.info("Swept {} expired QR payment attempt(s)", count);
        }
    }
}
