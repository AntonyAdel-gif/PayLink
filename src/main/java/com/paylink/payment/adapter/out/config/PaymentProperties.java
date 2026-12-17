package com.paylink.payment.adapter.out.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import com.paylink.payment.port.out.PaymentTimings;

/**
 * The time rules of brief section 2.6 that Payment uses, from {@code paylink.billers} and
 * {@code paylink.velocity} in application.yml.
 */
@ConfigurationProperties(prefix = "paylink")
record PaymentProperties(@DefaultValue Billers billers, @DefaultValue Velocity velocity) implements PaymentTimings {

    @Override
    public List<Duration> unknownRequeryDelays() {
        return billers.unknownRequeryDelays();
    }

    @Override
    public Duration velocityWindow() {
        return velocity.window();
    }

    /** {@code unknown-requery-delays}: 1m, 5m, 15m. */
    record Billers(@DefaultValue({"1m", "5m", "15m"}) List<Duration> unknownRequeryDelays) {

        Billers {
            unknownRequeryDelays = List.copyOf(unknownRequeryDelays);
        }
    }

    /** {@code window}: 60s. */
    record Velocity(@DefaultValue("60s") Duration window) {
    }
}
