package com.paylink.fees.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository for fees.promotions. */
interface PromotionJpaRepository extends JpaRepository<PromotionEntity, UUID> {

    List<PromotionEntity> findByBillerId(UUID billerId);
}
