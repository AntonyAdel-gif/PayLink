package com.paylink.reconciliation.adapter.out.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentOutcomeJpaRepository extends JpaRepository<PaymentOutcomeEntity, String> {

    List<PaymentOutcomeEntity> findByBillerCodeAndPaymentDate(String billerCode, LocalDate paymentDate);

    List<PaymentOutcomeEntity> findByPaymentReferenceIn(Collection<String> paymentReferences);
}
