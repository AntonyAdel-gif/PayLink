package com.paylink.mock.topupnet;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * The body TopUpNet POSTs to PayLink's callback URL, e.g.
 * {"requestId":"PL-4001","transactionId":"TUN-000001","status":"SUCCESS","msisdn":"01012345678",
 * "amount":50.00,"failureCode":null,"completedAt":"2026-12-17T10:02:00Z"}.
 */
public record TopUpCallback(
        String requestId,
        String transactionId,
        String status,
        String msisdn,
        BigDecimal amount,
        String failureCode,
        Instant completedAt) {
}
