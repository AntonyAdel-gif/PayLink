package com.paylink.fees.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for fees.fee_rules. */
interface FeeRuleJpaRepository extends JpaRepository<FeeRuleEntity, UUID> {
}
