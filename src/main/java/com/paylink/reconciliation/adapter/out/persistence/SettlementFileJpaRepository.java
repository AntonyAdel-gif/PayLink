package com.paylink.reconciliation.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface SettlementFileJpaRepository extends JpaRepository<SettlementFileEntity, UUID> {
}
