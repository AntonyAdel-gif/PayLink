package com.paylink.wallet.domain;

/** Who a user is. Decides which actions and limits apply. */
public enum Role {
    CUSTOMER,
    AGENT,
    ADMIN,
    SUPPORT
}
