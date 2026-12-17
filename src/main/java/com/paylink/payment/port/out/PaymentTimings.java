package com.paylink.payment.port.out;

import java.time.Duration;
import java.util.List;

/** Time rules of brief section 2.6 that Payment needs, read from configuration. */
public interface PaymentTimings {

    /** When to re-query an Unknown payment, counted from the moment it became Unknown (1, 5 and 15 minutes). */
    List<Duration> unknownRequeryDelays();

    /** The velocity window (60 seconds): payment attempts in it are passed to the fraud check. */
    Duration velocityWindow();
}
