package com.paylink.payment.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data access to {@code payment.biller_callbacks}. */
interface BillerCallbackJpaRepository extends JpaRepository<BillerCallbackEntity, BillerCallbackEntity.Key> {
}
