package com.paylink.payment.adapter.in.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.paylink.payment.port.in.RequeryUnknownPaymentsUseCase;

/**
 * Looks for Unknown payments whose re-query time has come (FR-13). It runs often, and each payment carries its
 * own next re-query time (1, 5 and 15 minutes after it became Unknown), so the delays stay exact enough.
 */
@Component
class UnknownPaymentRequeryJob {

    private static final Logger LOG = LoggerFactory.getLogger(UnknownPaymentRequeryJob.class);

    private final RequeryUnknownPaymentsUseCase requery;

    UnknownPaymentRequeryJob(RequeryUnknownPaymentsUseCase requery) {
        this.requery = requery;
    }

    @Scheduled(fixedDelayString = "${paylink.billers.requery-poll-interval-ms:15000}",
            initialDelayString = "${paylink.billers.requery-poll-interval-ms:15000}")
    void requeryDuePayments() {
        int count = requery.requeryDuePayments();
        if (count > 0) {
            LOG.info("Re-queried {} payment(s) in Unknown", count);
        }
    }
}
