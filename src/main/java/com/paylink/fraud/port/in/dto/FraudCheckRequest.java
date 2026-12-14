package com.paylink.fraud.port.in.dto;

import java.time.Instant;
import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * Everything the fraud rules need, built by Payment Processing so Fraud never calls Payment
 * (avoids a dependency cycle). {@code paymentsInWindow} counts this account's payments in the velocity window.
 */
public record FraudCheckRequest(
        UUID userId,
        boolean verifiedAccount,
        boolean blocked,
        Money amount,
        Money paidToday,
        int paymentsInWindow,
        Instant now) {
}
