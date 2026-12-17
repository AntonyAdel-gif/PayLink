package com.paylink.fraud.adapter.out.config;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.paylink.common.domain.Money;
import com.paylink.fraud.adapter.out.config.LimitDefaultsProperties.LimitValues;
import com.paylink.fraud.adapter.out.config.LimitDefaultsProperties.Velocity;
import com.paylink.fraud.domain.Limits;
import com.paylink.fraud.port.out.LimitDefaults;

/**
 * {@link LimitDefaults} from application.yml. The values are checked once at startup, so a missing or wrong
 * value stops the application instead of letting payments through unchecked.
 */
@Component
public class LimitDefaultsAdapter implements LimitDefaults {

    private final Limits limits;

    public LimitDefaultsAdapter(LimitDefaultsProperties properties) {
        LimitValues values = properties.limits();
        if (values == null || values.daily() == null || values.singlePayment() == null) {
            throw new IllegalStateException("paylink.limits.daily and paylink.limits.single-payment are required");
        }
        Velocity velocity = properties.velocity();
        if (velocity == null || velocity.maxPayments() == null) {
            throw new IllegalStateException("paylink.velocity.max-payments, window and block-duration are required");
        }
        try {
            this.limits = new Limits(egp(values.daily().basic()), egp(values.daily().verified()),
                    egp(values.singlePayment().min()), egp(values.singlePayment().max()), velocity.maxPayments(),
                    velocity.window(), velocity.blockDuration());
        } catch (RuntimeException ex) {
            throw new IllegalStateException("paylink.limits / paylink.velocity are not valid: " + ex.getMessage(),
                    ex);
        }
    }

    @Override
    public Limits defaults() {
        return limits;
    }

    private static Money egp(BigDecimal amount) {
        return amount == null ? null : Money.egp(amount);
    }
}
