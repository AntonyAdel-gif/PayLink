package com.paylink.payment.port.out.biller;

import java.util.Map;

import com.paylink.common.domain.Money;

/**
 * A payment sent to a biller. Deliberately not the Payment entity: adapters must not depend on the domain.
 * {@code paymentReference} is the unique reference the biller echoes back.
 */
public record BillerPaymentRequest(
        String paymentReference,
        String billerCode,
        String accountRef,
        Map<String, String> fields,
        Money amount) {

    public BillerPaymentRequest {
        fields = Map.copyOf(fields);
    }
}
