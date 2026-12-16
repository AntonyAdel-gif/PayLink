package com.paylink.catalog.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for catalog.services. */
interface CatalogServiceJpaRepository extends JpaRepository<CatalogServiceEntity, UUID> {

    List<CatalogServiceEntity> findByBillerIdAndActiveTrueOrderByName(UUID billerId);
}
