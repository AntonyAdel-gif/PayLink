package com.paylink.mock.common;

/** How a mock biller behaves, switched at runtime with PUT /admin/behaviour. */
public enum BehaviourMode {
    /** Answers normally. */
    NORMAL,
    /** Waits {@code delayMs} before answering every request (hard case 2: 12000 ms against a 10 s timeout). */
    SLOW,
    /** Refuses every payment with {@code errorCode} (hard case 3). Inquiries still work. */
    REFUSE,
    /** Answers every biller request with "service unavailable" (Resilience NFR: one biller down). */
    DOWN
}
