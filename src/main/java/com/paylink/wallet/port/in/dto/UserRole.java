package com.paylink.wallet.port.in.dto;

/** Who a user is. Decides which endpoints and limits apply. */
public enum UserRole {
    CUSTOMER,
    AGENT,
    ADMIN,
    SUPPORT
}
