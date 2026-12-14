package com.paylink.audit.port.in.dto;

/** What was done. Every money movement and admin action has one (FR-25). */
public enum AuditAction {
    WALLET_TOPUP,
    HOLD_PLACED,
    HOLD_CAPTURED,
    HOLD_RELEASED,
    FEE_INCOME,
    COMMISSION_PAID,
    REFUND,
    ACCOUNT_REGISTERED,
    ACCOUNT_UPGRADED,
    ACCOUNT_BLOCKED,
    ACCOUNT_UNBLOCKED,
    REFUND_REQUESTED,
    REFUND_DECIDED,
    BILLER_CHANGED,
    SERVICE_CHANGED,
    FEE_RULE_CHANGED,
    PROMOTION_CHANGED,
    LIMITS_CHANGED
}
