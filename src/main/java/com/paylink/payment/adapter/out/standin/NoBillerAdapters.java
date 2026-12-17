package com.paylink.payment.adapter.out.standin;

import org.springframework.stereotype.Component;

import com.paylink.common.domain.DomainException;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerGatewayProvider;

/**
 * TEMPORARY: there are no biller adapters yet, so every inquiry and payment is refused before any payment is
 * created or any money is held. Delete this class when Biller Integration's {@code BillerAdapterFactory} is
 * merged.
 */
@Component
class NoBillerAdapters implements BillerGatewayProvider {

    @Override
    public BillerGateway forBiller(String billerCode) {
        throw new DomainException("BILLER_NOT_SUPPORTED", "No adapter is available for biller " + billerCode
                + " yet");
    }
}
