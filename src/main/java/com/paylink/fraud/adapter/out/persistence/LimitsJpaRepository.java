package com.paylink.fraud.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for fraud.limits. */
interface LimitsJpaRepository extends JpaRepository<LimitsEntity, Integer> {
}
