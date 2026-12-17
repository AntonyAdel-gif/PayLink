package com.paylink.fraud.adapter.out.config;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code paylink.limits} and {@code paylink.velocity} blocks of application.yml. */
@ConfigurationProperties(prefix = "paylink")
public record LimitDefaultsProperties(LimitValues limits, Velocity velocity) {

    /** {@code limits.daily} and {@code limits.single-payment}, in EGP. */
    public record LimitValues(Daily daily, SinglePayment singlePayment) {
    }

    /** {@code daily.basic} and {@code daily.verified}. */
    public record Daily(BigDecimal basic, BigDecimal verified) {
    }

    /** {@code single-payment.min} and {@code single-payment.max}. */
    public record SinglePayment(BigDecimal min, BigDecimal max) {
    }

    /** {@code max-payments}, {@code window} (e.g. 60s) and {@code block-duration} (e.g. 10m). */
    public record Velocity(Integer maxPayments, Duration window, Duration blockDuration) {
    }
}
