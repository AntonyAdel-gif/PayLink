package com.paylink.fees.application;

import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.catalog.port.in.GetServiceDetailsUseCase;
import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.fees.domain.CommissionPolicy;
import com.paylink.fees.domain.FeeCalculator;
import com.paylink.fees.domain.FeeRule;
import com.paylink.fees.domain.FeeStrategy;
import com.paylink.fees.domain.Promotion;
import com.paylink.fees.port.in.CalculateCommissionUseCase;
import com.paylink.fees.port.in.CalculateFeeUseCase;
import com.paylink.fees.port.in.ManageFeeRulesUseCase;
import com.paylink.fees.port.in.dto.CreatePromotionCommand;
import com.paylink.fees.port.in.dto.FeeQuery;
import com.paylink.fees.port.in.dto.FeeRuleView;
import com.paylink.fees.port.in.dto.PromotionView;
import com.paylink.fees.port.in.dto.SetFeeRuleCommand;
import com.paylink.fees.port.out.FeeDefaults;
import com.paylink.fees.port.out.FeeRuleRepository;
import com.paylink.fees.port.out.PromotionRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The Fees and Commissions use cases (FR-16, FR-17, FR-24).
 *
 * <p>A service's fee is the rule an admin set for it in fees.fee_rules; without one, the default of its category
 * from configuration (brief section 2.6). A promotion of the biller on the payment date makes the fee 0.
 */
@Service
public class FeeService implements CalculateFeeUseCase, CalculateCommissionUseCase, ManageFeeRulesUseCase {

    private final FeeRuleRepository feeRules;
    private final PromotionRepository promotions;
    private final FeeDefaults defaults;
    private final GetServiceDetailsUseCase catalog;
    private final FeesAuditTrail audit;
    private final Clock clock;
    private final FeeCalculator calculator = new FeeCalculator();

    FeeService(FeeRuleRepository feeRules, PromotionRepository promotions, FeeDefaults defaults,
            GetServiceDetailsUseCase catalog, FeesAuditTrail audit, Clock clock) {
        this.feeRules = feeRules;
        this.promotions = promotions;
        this.defaults = defaults;
        this.catalog = catalog;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Money calculateFee(FeeQuery query) {
        Objects.requireNonNull(query, "query");
        Objects.requireNonNull(query.serviceId(), "serviceId");
        Objects.requireNonNull(query.billerId(), "billerId");
        Objects.requireNonNull(query.amount(), "amount");
        LocalDate date = query.date() != null ? query.date() : LocalDate.now(clock);
        return calculator.calculate(strategyFor(query.serviceId()), query.amount(), query.billerId(), date,
                promotions.findByBillerId(query.billerId()));
    }

    @Override
    public Money calculateCommission(Money fee) {
        Objects.requireNonNull(fee, "fee");
        return new CommissionPolicy(defaults.agentCommissionPercent()).commissionFor(fee);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeeRuleView> listFeeRules() {
        return feeRules.findAll().stream().map(FeeRuleMapper::toView).toList();
    }

    @Override
    @Transactional
    public FeeRuleView setFeeRule(SetFeeRuleCommand command) {
        Objects.requireNonNull(command, "command");
        FeeRule rule = FeeRuleMapper.toRule(command.rule());
        catalog.getService(rule.serviceId()); // throws NotFoundException for an unknown service
        String old = feeRules.findByServiceId(rule.serviceId())
                .map(existing -> FeeRuleMapper.describe(existing.strategy()))
                .orElse("default of the category");
        FeeRule saved = feeRules.save(rule);
        audit.record(command.actorId(), AuditAction.FEE_RULE_CHANGED, FeesAuditTrail.ENTITY_FEE_RULE,
                saved.serviceId(), "old: " + old + "; new: " + FeeRuleMapper.describe(saved.strategy()));
        return FeeRuleMapper.toView(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PromotionView> listPromotions() {
        return promotions.findAll().stream().map(FeeService::toView).toList();
    }

    @Override
    @Transactional
    public PromotionView createPromotion(CreatePromotionCommand command) {
        Objects.requireNonNull(command, "command");
        Promotion promotion = promotions.save(
                Promotion.create(command.billerId(), command.startDate(), command.endDate()));
        audit.record(command.actorId(), AuditAction.PROMOTION_CHANGED, FeesAuditTrail.ENTITY_PROMOTION,
                promotion.id(), "zero fee for biller " + promotion.billerId() + " from " + promotion.startDate()
                        + " to " + promotion.endDate());
        return toView(promotion);
    }

    private FeeStrategy strategyFor(UUID serviceId) {
        Optional<FeeRule> rule = feeRules.findByServiceId(serviceId);
        if (rule.isPresent()) {
            return rule.get().strategy();
        }
        BillerCategory category = catalog.getService(serviceId).category();
        return defaults.forCategory(category).orElseThrow(() -> new DomainException("FEE_RULE_MISSING",
                "no fee rule for service " + serviceId + " and no default for " + category));
    }

    private static PromotionView toView(Promotion promotion) {
        return new PromotionView(promotion.id(), promotion.billerId(), promotion.startDate(), promotion.endDate());
    }
}
