package com.paylink.fees.adapter.out.persistence;

import com.paylink.fees.domain.Promotion;
import com.paylink.fees.port.out.PromotionRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** {@link PromotionRepository} on SQL Server. */
@Component
public class PromotionPersistenceAdapter implements PromotionRepository {

    private final PromotionJpaRepository repository;

    public PromotionPersistenceAdapter(PromotionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Promotion> findByBillerId(UUID billerId) {
        return repository.findByBillerId(billerId).stream().map(PromotionPersistenceAdapter::toDomain).toList();
    }

    @Override
    public List<Promotion> findAll() {
        return repository.findAll().stream().map(PromotionPersistenceAdapter::toDomain).toList();
    }

    @Override
    public Promotion save(Promotion promotion) {
        return toDomain(repository.save(new PromotionEntity(promotion.id(), promotion.billerId(),
                promotion.startDate(), promotion.endDate())));
    }

    private static Promotion toDomain(PromotionEntity entity) {
        return new Promotion(entity.getId(), entity.getBillerId(), entity.getStartDate(), entity.getEndDate());
    }
}
