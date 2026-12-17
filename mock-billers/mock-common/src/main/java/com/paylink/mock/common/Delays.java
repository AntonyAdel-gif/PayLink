package com.paylink.mock.common;

import java.util.concurrent.ThreadLocalRandom;

/** Small helpers for simulated network and processing delays. */
public final class Delays {

    private Delays() {
    }

    /** Sleeps {@code millis} ms. Keeps the interrupt flag if interrupted. */
    public static void sleep(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Sleeps a random time between {@code minMillis} and {@code maxMillis} (both inclusive). */
    public static void sleepBetween(long minMillis, long maxMillis) {
        if (maxMillis <= minMillis) {
            sleep(minMillis);
            return;
        }
        sleep(ThreadLocalRandom.current().nextLong(minMillis, maxMillis + 1));
    }
}
