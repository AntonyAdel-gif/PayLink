package com.paylink.wallet.port.out;

import com.paylink.common.domain.Money;

/** FR-4: charges a bank card for a top-up. In this project the card network is simulated. */
public interface CardGateway {

    /** True when the card was charged; false when it was declined (then no ledger entry is written). */
    boolean charge(String cardNumber, Money amount);
}
