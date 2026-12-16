package com.paylink.fees.adapter.out.persistence;

import com.paylink.common.domain.Money;
import com.paylink.fees.domain.FeeRule;
import com.paylink.fees.domain.FeeStrategy;
import com.paylink.fees.domain.FixedFee;
import com.paylink.fees.domain.PercentageFee;
import com.paylink.fees.domain.TieredFee;
import com.paylink.fees.port.out.FeeRuleRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** {@link FeeRuleRepository} on SQL Server. Maps between {@link FeeRuleEntity} rows and domain strategies. */
@Component
public class FeeRulePersistenceAdapter implements FeeRuleRepository {

    private static final String FIXED = "FIXED";
    private static final String PERCENTAGE = "PERCENTAGE";
    private static final String TIERED = "TIERED";

    private final FeeRuleJpaRepository repository;

    public FeeRulePersistenceAdapter(FeeRuleJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<FeeRule> findByServiceId(UUID serviceId) {
        return repository.findById(serviceId).map(FeeRulePersistenceAdapter::toDomain);
    }

    @Override
    public List<FeeRule> findAll() {
        return repository.findAll().stream().map(FeeRulePersistenceAdapter::toDomain).toList();
    }

    @Override
    public FeeRule save(FeeRule rule) {
        return toDomain(repository.save(toEntity(rule)));
    }

    private static FeeRuleEntity toEntity(FeeRule rule) {
        FeeStrategy strategy = rule.strategy();
        if (strategy instanceof FixedFee(Money fee)) {
            FeeRuleEntity entity = new FeeRuleEntity(rule.serviceId(), FIXED);
            entity.setFixedAmount(fee.amount());
            return entity;
        }
        if (strategy instanceof PercentageFee(var percent, Money minimumFee)) {
            FeeRuleEntity entity = new FeeRuleEntity(rule.serviceId(), PERCENTAGE);
            entity.setPercent(percent);
            entity.setMinimumFee(minimumFee.amount());
            return entity;
        }
        TieredFee tiered = (TieredFee) strategy;
        FeeRuleEntity entity = new FeeRuleEntity(rule.serviceId(), TIERED);
        entity.setTierThreshold(tiered.threshold().amount());
        entity.setLowFee(tiered.lowFee().amount());
        entity.setHighFee(tiered.highFee().amount());
        return entity;
    }

    private static FeeRule toDomain(FeeRuleEntity entity) {
        FeeStrategy strategy;
        if (FIXED.equals(entity.getFeeType())) {
            strategy = new FixedFee(Money.egp(entity.getFixedAmount()));
        } else if (PERCENTAGE.equals(entity.getFeeType())) {
            strategy = new PercentageFee(entity.getPercent().stripTrailingZeros(),
                    Money.egp(entity.getMinimumFee()));
        } else if (TIERED.equals(entity.getFeeType())) {
            strategy = new TieredFee(Money.egp(entity.getTierThreshold()), Money.egp(entity.getLowFee()),
                    Money.egp(entity.getHighFee()));
        } else {
            throw new IllegalStateException("unknown fee type in fees.fee_rules: " + entity.getFeeType());
        }
        return new FeeRule(entity.getServiceId(), strategy);
    }
}
