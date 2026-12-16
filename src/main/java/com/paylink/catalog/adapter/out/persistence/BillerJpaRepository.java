package com.paylink.catalog.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for catalog.billers. */
interface BillerJpaRepository extends JpaRepository<BillerEntity, UUID> {

    boolean existsByCode(String code);

    List<BillerEntity> findByActiveTrueOrderByName();
}
