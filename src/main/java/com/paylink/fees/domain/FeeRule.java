package com.paylink.fees.domain;

import java.util.Objects;
import java.util.UUID;

/** The fee strategy an admin set for one service (FR-24). */
public record FeeRule(UUID serviceId, FeeStrategy strategy) {

    public FeeRule {
        Objects.requireNonNull(serviceId, "serviceId");
        Objects.requireNonNull(strategy, "strategy");
    }
}
