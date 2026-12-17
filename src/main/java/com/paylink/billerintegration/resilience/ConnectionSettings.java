package com.paylink.billerintegration.resilience;

import java.time.Duration;
import java.util.Objects;

/**
 * How PayLink connects to one biller.
 *
 * @param billerCode         e.g. ELECTROCO, used in logs and errors
 * @param baseUrl            e.g. http://electroco:8080
 * @param timeout            the most a whole call may take; after that the answer is "no answer"
 * @param maxConcurrentCalls the bulkhead size: calls to this biller that may be open at once
 */
public record ConnectionSettings(String billerCode, String baseUrl, Duration timeout, int maxConcurrentCalls) {

    public ConnectionSettings {
        Objects.requireNonNull(billerCode, "billerCode");
        Objects.requireNonNull(timeout, "timeout");
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("base-url of " + billerCode + " is not configured");
        }
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout of " + billerCode + " must be positive");
        }
        if (maxConcurrentCalls < 1) {
            throw new IllegalArgumentException("max-concurrent-calls of " + billerCode + " must be at least 1");
        }
        baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
