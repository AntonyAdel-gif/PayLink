package com.paylink.wallet.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data access to {@code wallet.refund_requests}. */
interface RefundRequestJpaRepository extends JpaRepository<RefundRequestEntity, UUID> {

    boolean existsByPaymentReference(String paymentReference);
}
