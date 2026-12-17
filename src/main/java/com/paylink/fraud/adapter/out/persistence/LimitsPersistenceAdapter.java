package com.paylink.fraud.adapter.out.persistence;

import java.time.Duration;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.paylink.common.domain.Money;
import com.paylink.fraud.domain.Limits;
import com.paylink.fraud.port.out.LimitsRepository;

/** {@link LimitsRepository} on SQL Server: one row, replaced on every change. */
@Component
public class LimitsPersistenceAdapter implements LimitsRepository {

    private final LimitsJpaRepository repository;

    public LimitsPersistenceAdapter(LimitsJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Limits> find() {
        return repository.findById(LimitsEntity.ONLY_ROW).map(LimitsPersistenceAdapter::toDomain);
    }

    @Override
    public Limits save(Limits limits) {
        return toDomain(repository.save(new LimitsEntity(limits.basicDailyLimit().amount(),
                limits.verifiedDailyLimit().amount(), limits.minSinglePayment().amount(),
                limits.maxSinglePayment().amount(), limits.velocityMaxPayments(),
                limits.velocityWindow().toSeconds(), limits.velocityBlockDuration().toSeconds())));
    }

    private static Limits toDomain(LimitsEntity entity) {
        return new Limits(Money.egp(entity.getBasicDailyLimit()), Money.egp(entity.getVerifiedDailyLimit()),
                Money.egp(entity.getMinSinglePayment()), Money.egp(entity.getMaxSinglePayment()),
                entity.getVelocityMaxPayments(), Duration.ofSeconds(entity.getVelocityWindowSeconds()),
                Duration.ofSeconds(entity.getVelocityBlockSeconds()));
    }
}
