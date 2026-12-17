package com.paylink.billerintegration.electroco;

import com.paylink.billerintegration.resilience.BillerConnection;
import com.paylink.common.domain.Money;

/**
 * One version of ElectroCo's API (Strategy pattern). {@link ElectroCoAdapter} picks v1 or v2 from
 * configuration, so the Phase 2 change request touches only this package and application.yml.
 *
 * <p>Implementations speak ElectroCo's wire format and return neutral records in pounds; they throw
 * {@link ElectroCoCallException} for an error answer and let transport failures (timeout, connection
 * refused) through as Spring's RestClientException.
 */
interface ElectroCoApi {

    Bill inquire(BillerConnection connection, String meterNumber);

    Answer pay(BillerConnection connection, String reference, String meterNumber, Money amount);

    Answer status(BillerConnection connection, String reference);

    /** An ElectroCo bill, converted to pounds. */
    record Bill(String meterNumber, String customerName, Money amountDue, String billNumber) {
    }

    /** ElectroCo's answer to a payment or status query. {@code paid} false means refused. */
    record Answer(boolean paid, String receiptNumber, String errorCode, String message) {
    }
}
