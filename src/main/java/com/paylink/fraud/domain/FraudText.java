package com.paylink.fraud.domain;

import java.time.Duration;
import java.util.Locale;

import com.paylink.common.domain.Money;

/** Formats values for rejection reasons, e.g. "10,000.00 EGP" and "10 minutes". */
final class FraudText {

    private static final long SECONDS_PER_MINUTE = 60;

    private FraudText() {
    }

    static String money(Money money) {
        return String.format(Locale.ROOT, "%,.2f %s", money.amount(), money.currency());
    }

    static String seconds(Duration duration) {
        return duration.toSeconds() + " seconds";
    }

    /** Whole minutes as minutes, anything else as seconds. */
    static String duration(Duration duration) {
        long seconds = duration.toSeconds();
        if (seconds >= SECONDS_PER_MINUTE && seconds % SECONDS_PER_MINUTE == 0) {
            return seconds / SECONDS_PER_MINUTE + " minutes";
        }
        return seconds(duration);
    }
}
