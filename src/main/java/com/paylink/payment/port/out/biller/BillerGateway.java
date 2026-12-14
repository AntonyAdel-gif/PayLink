package com.paylink.payment.port.out.biller;

/**
 * The port every biller adapter implements (Adapter pattern). One implementation per biller lives in
 * com.paylink.billerintegration; Payment Processing never refers to a concrete adapter.
 * Adapters translate protocol, field names, units and error codes, and enforce the timeout.
 */
public interface BillerGateway {

    /** The biller this adapter talks to, e.g. ELECTROCO. Matches the catalog's biller code. */
    String billerCode();

    /** @throws BillInquiryException if there is no bill or the biller is unavailable */
    BillInfo inquire(BillInquiryRequest request);

    /** Never throws for a biller refusal or timeout: those are outcomes in the result. */
    BillerResult pay(BillerPaymentRequest request);

    /** Re-query a payment's status (used for payments in Unknown). */
    BillerResult queryStatus(String paymentReference);
}
