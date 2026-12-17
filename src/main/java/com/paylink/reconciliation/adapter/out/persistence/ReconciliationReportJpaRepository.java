package com.paylink.reconciliation.adapter.out.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface ReconciliationReportJpaRepository extends JpaRepository<ReconciliationReportEntity, UUID> {

    List<ReconciliationReportEntity> findBySettlementDateOrderByRunAtDesc(LocalDate settlementDate);
}
