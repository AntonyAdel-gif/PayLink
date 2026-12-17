package com.paylink.payment.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data access to {@code payment.payment_status_history}. */
interface PaymentHistoryJpaRepository extends JpaRepository<PaymentHistoryEntity, UUID> {

    List<PaymentHistoryEntity> findByPaymentIdOrderBySeq(UUID paymentId);

    long countByPaymentId(UUID paymentId);
}
