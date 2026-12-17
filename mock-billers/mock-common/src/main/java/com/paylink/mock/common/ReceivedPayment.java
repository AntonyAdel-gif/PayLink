package com.paylink.mock.common;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A payment as the biller recorded it. Amounts are in Egyptian pounds with 2 decimals.
 *
 * @param paymentReference PayLink's unique reference, echoed back by the biller
 * @param billerReference  the biller's own receipt or transaction number (null until it has one)
 * @param account          meter number, account number or phone number
 * @param amount           amount the biller received for the bill (without PayLink's fee)
 * @param status           what the biller decided
 * @param receivedAt       when the biller received the request
 * @param errorCode        the biller's error code when the payment was refused or failed
 */
public record ReceivedPayment(
        String paymentReference,
        String billerReference,
        String account,
        BigDecimal amount,
        Status status,
        Instant receivedAt,
        String errorCode) {

    /** What the biller decided about a payment. */
    public enum Status {
        /** Accepted, final answer still to come (TopUpNet). */
        PENDING,
        /** Paid: listed in the settlement file. */
        PAID,
        /** Refused immediately (ElectroCo, AquaCo). */
        REFUSED,
        /** Accepted first, then failed (TopUpNet callback "failed"). */
        FAILED
    }

    public ReceivedPayment withOutcome(Status newStatus, String newErrorCode) {
        return new ReceivedPayment(paymentReference, billerReference, account, amount, newStatus, receivedAt,
                newErrorCode);
    }
}
