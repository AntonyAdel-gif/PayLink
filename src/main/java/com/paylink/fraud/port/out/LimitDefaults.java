package com.paylink.fraud.port.out;

import com.paylink.fraud.domain.Limits;

/**
 * The limits of brief section 2.6 from configuration ({@code paylink.limits} and {@code paylink.velocity}).
 * Used until an admin saves other limits.
 */
@FunctionalInterface
public interface LimitDefaults {

    Limits defaults();
}
