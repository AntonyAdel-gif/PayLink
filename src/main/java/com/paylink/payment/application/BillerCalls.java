package com.paylink.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;

/**
 * Calls a biller adapter. Adapters should never throw for a refusal or a timeout, but if one throws anyway
 * the answer is treated as "no answer": the payment becomes Unknown and the money stays held, because the
 * biller may still have received it. Treating it as a refusal could refund a bill that was paid.
 */
final class BillerCalls {

    private static final Logger LOG = LoggerFactory.getLogger(BillerCalls.class);

    private BillerCalls() {
    }

    static BillerResult pay(BillerGateway gateway, BillerPaymentRequest request) {
        try {
            return gateway.pay(request);
        } catch (RuntimeException ex) {
            LOG.warn("Biller {} threw while paying {}; treating it as no answer", gateway.billerCode(),
                    request.paymentReference(), ex);
            return BillerResult.timeout();
        }
    }

    static BillerResult queryStatus(BillerGateway gateway, String paymentReference) {
        try {
            return gateway.queryStatus(paymentReference);
        } catch (RuntimeException ex) {
            LOG.warn("Biller {} threw while re-querying {}; trying again later", gateway.billerCode(),
                    paymentReference, ex);
            return BillerResult.timeout();
        }
    }
}
