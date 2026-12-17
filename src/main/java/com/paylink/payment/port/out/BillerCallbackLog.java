package com.paylink.payment.port.out;

import java.time.Instant;

/** Remembers which biller callbacks were already processed, so a duplicate is ignored (hard case 6). */
public interface BillerCallbackLog {

    /** @return false if this callback id was already recorded for this biller */
    boolean recordIfNew(String billerCode, String callbackId, String paymentReference, Instant receivedAt);
}
