package com.paylink.fees.port.out;

import com.paylink.fees.domain.FeeRule;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Stores the fee rules admins set per service (table fees.fee_rules). */
public interface FeeRuleRepository {

    Optional<FeeRule> findByServiceId(UUID serviceId);

    List<FeeRule> findAll();

    /** Inserts the rule, or replaces the service's existing rule. */
    FeeRule save(FeeRule rule);
}
