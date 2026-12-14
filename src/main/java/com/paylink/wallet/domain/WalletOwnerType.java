package com.paylink.wallet.domain;

/** Who owns a wallet. SYSTEM is PayLink's own fee-income wallet, which also pays agent commissions. */
public enum WalletOwnerType {
    CUSTOMER,
    AGENT,
    SYSTEM
}
