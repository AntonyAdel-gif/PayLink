package com.paylink.fees.port.out;

import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.fees.domain.FeeStrategy;
import java.math.BigDecimal;
import java.util.Optional;

/**
 * The fee values of brief section 2.6 from configuration ({@code paylink.fees} and {@code paylink.commission}).
 * A service without its own rule in fees.fee_rules uses the default of its category.
 */
public interface FeeDefaults {

    Optional<FeeStrategy> forCategory(BillerCategory category);

    /** The agent's share of the service fee, e.g. 40. */
    BigDecimal agentCommissionPercent();
}
