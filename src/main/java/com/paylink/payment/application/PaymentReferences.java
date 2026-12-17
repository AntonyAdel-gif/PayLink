package com.paylink.payment.application;

import java.security.SecureRandom;
import java.util.Locale;

/** Creates the unique payment reference shown to the customer and sent to the biller, e.g. PL-7F3A09C21B4E. */
final class PaymentReferences {

    private static final SecureRandom RANDOM = new SecureRandom();

    private PaymentReferences() {
    }

    static String next() {
        return "PL-" + String.format(Locale.ROOT, "%012X", RANDOM.nextLong() & 0xFFFF_FFFF_FFFFL);
    }
}
