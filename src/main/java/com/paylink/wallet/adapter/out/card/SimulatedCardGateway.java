package com.paylink.wallet.adapter.out.card;

import org.springframework.stereotype.Component;

import com.paylink.common.domain.Money;
import com.paylink.wallet.port.out.CardGateway;

/**
 * Simulated card network for top-ups (FR-4: "simulated card"). A card number ending in {@value #DECLINED_SUFFIX}
 * is declined (for example 4000 0000 0000 0002); every other card is approved. Nothing is stored.
 */
@Component
class SimulatedCardGateway implements CardGateway {

    static final String DECLINED_SUFFIX = "0002";

    @Override
    public boolean charge(String cardNumber, Money amount) {
        String digits = cardNumber.replaceAll("[\\s-]", "");
        return !digits.endsWith(DECLINED_SUFFIX);
    }
}
