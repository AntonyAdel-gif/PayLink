package com.paylink.wallet.domain;

/** FR-27: a refund request waits as PENDING until support approves or rejects it. */
public enum RefundRequestStatus {
    PENDING,
    APPROVED,
    REJECTED
}
