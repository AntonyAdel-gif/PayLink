package com.paylink.fees.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import com.paylink.catalog.port.in.GetServiceDetailsUseCase;
import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.fees.domain.FeeRule;
import com.paylink.fees.domain.FeeStrategy;
import com.paylink.fees.domain.FixedFee;
import com.paylink.fees.domain.PercentageFee;
import com.paylink.fees.domain.Promotion;
import com.paylink.fees.port.in.dto.CreatePromotionCommand;
import com.paylink.fees.port.in.dto.FeeQuery;
import com.paylink.fees.port.in.dto.FeeRuleView;
import com.paylink.fees.port.in.dto.FeeType;
import com.paylink.fees.port.in.dto.PromotionView;
import com.paylink.fees.port.in.dto.SetFeeRuleCommand;
import com.paylink.fees.port.out.FeeDefaults;
import com.paylink.fees.port.out.FeeRuleRepository;
import com.paylink.fees.port.out.PromotionRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Use cases of the Fees module, tested with in-memory fakes instead of a database. */
class FeeServiceTest {

    private static final UUID ELECTROCO = UUID.randomUUID();
    private static final UUID AQUACO = UUID.randomUUID();
    private static final UUID ELECTRICITY = UUID.randomUUID();
    private static final UUID WATER = UUID.randomUUID();
    private static final UUID ADMIN = UUID.randomUUID();

    private final InMemoryFeeRules rules = new InMemoryFeeRules();
    private final InMemoryPromotions promotions = new InMemoryPromotions();
    private final RecordingAudit audit = new RecordingAudit();
    private final FakeCatalog catalog = new FakeCatalog();
    private final Clock clock = Clock.fixed(LocalDate.of(2026, 12, 3).atStartOfDay().toInstant(ZoneOffset.UTC),
            ZoneOffset.UTC);

    private final FeeService service = new FeeService(rules, promotions, new SectionTwoSixDefaults(), catalog,
            new FeesAuditTrail(audit), clock);

    FeeServiceTest() {
        catalog.add(ELECTRICITY, ELECTROCO, BillerCategory.ELECTRICITY);
        catalog.add(WATER, AQUACO, BillerCategory.WATER);
    }

    @Test
    void usesTheCategoryDefaultWhenTheServiceHasNoRule() {
        // US-9: a 350.00 electricity bill has a fee of 2.50
        assertThat(service.calculateFee(query(ELECTRICITY, ELECTROCO, "350.00", LocalDate.of(2026, 12, 8))))
                .isEqualTo(Money.egp("2.50"));
    }

    @Test
    void usesTheRuleAnAdminSetForTheService() {
        // US-20 AC1: the admin changes the electricity fee to 3.00; the next payment uses 3.00
        service.setFeeRule(new SetFeeRuleCommand(fixed(ELECTRICITY, "3.00"), ADMIN));

        assertThat(service.calculateFee(query(ELECTRICITY, ELECTROCO, "350.00", LocalDate.of(2026, 12, 8))))
                .isEqualTo(Money.egp("3.00"));
    }

    @Test
    void isZeroDuringAPromotionAndNormalAfterIt() {
        // US-16 AC3: promotion on AquaCo from 1 to 7 December
        service.createPromotion(
                new CreatePromotionCommand(AQUACO, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), ADMIN));

        assertThat(service.calculateFee(query(WATER, AQUACO, "120.00", LocalDate.of(2026, 12, 3))))
                .isEqualTo(Money.ZERO);
        assertThat(service.calculateFee(query(WATER, AQUACO, "120.00", LocalDate.of(2026, 12, 8))))
                .isEqualTo(Money.egp("2.50"));
    }

    @Test
    void usesTodayFromTheClockWhenTheQueryHasNoDate() {
        service.createPromotion(
                new CreatePromotionCommand(AQUACO, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), ADMIN));

        assertThat(service.calculateFee(query(WATER, AQUACO, "120.00", null))).isEqualTo(Money.ZERO);
    }

    @Test
    void failsWhenTheServiceHasNoRuleAndItsCategoryHasNoDefault() {
        UUID internet = UUID.randomUUID();
        catalog.add(internet, UUID.randomUUID(), BillerCategory.INTERNET);

        assertThatThrownBy(() -> service.calculateFee(query(internet, UUID.randomUUID(), "100.00", null)))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("FEE_RULE_MISSING");
    }

    @Test
    void paysTheAgentFortyPercentOfTheFee() {
        // US-17: 40 % of 2.50 is 1.00
        assertThat(service.calculateCommission(Money.egp("2.50"))).isEqualTo(Money.egp("1.00"));
    }

    @Test
    void setFeeRuleIsAuditedWithTheOldAndNewValues() {
        // US-20 AC2: who changed it, and the old and new values (Audit adds the time)
        service.setFeeRule(new SetFeeRuleCommand(fixed(ELECTRICITY, "3.00"), ADMIN));

        RecordAuditCommand record = audit.records.getFirst();
        assertThat(record.actorId()).isEqualTo(ADMIN);
        assertThat(record.actorRole()).isEqualTo("ADMIN");
        assertThat(record.action()).isEqualTo(AuditAction.FEE_RULE_CHANGED);
        assertThat(record.entityType()).isEqualTo("FEE_RULE");
        assertThat(record.entityId()).isEqualTo(ELECTRICITY.toString());
        assertThat(record.reason()).contains("old: default", "new: FIXED 3.00 EGP");
    }

    @Test
    void setFeeRuleRejectsARuleWithMissingFields() {
        FeeRuleView noPercent = new FeeRuleView(ELECTRICITY, FeeType.PERCENTAGE, null, null, Money.egp("1.00"),
                null, null, null);

        assertThatThrownBy(() -> service.setFeeRule(new SetFeeRuleCommand(noPercent, ADMIN)))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_FEE_RULE");
        assertThat(audit.records).isEmpty();
    }

    @Test
    void setFeeRuleRejectsAnUnknownService() {
        assertThatThrownBy(() -> service.setFeeRule(new SetFeeRuleCommand(fixed(UUID.randomUUID(), "3.00"), ADMIN)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void listFeeRulesReturnsTheRulesAdminsSet() {
        FeeRuleView mobile = new FeeRuleView(WATER, FeeType.PERCENTAGE, null, new BigDecimal("1.5"),
                Money.egp("1.00"), null, null, null);
        service.setFeeRule(new SetFeeRuleCommand(mobile, ADMIN));

        assertThat(service.listFeeRules()).containsExactly(mobile);
    }

    @Test
    void createPromotionIsSavedListedAndAudited() {
        PromotionView created = service.createPromotion(
                new CreatePromotionCommand(AQUACO, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), ADMIN));

        assertThat(service.listPromotions()).containsExactly(created);
        assertThat(audit.records.getFirst().action()).isEqualTo(AuditAction.PROMOTION_CHANGED);
        assertThat(audit.records.getFirst().entityType()).isEqualTo("PROMOTION");
    }

    private static FeeQuery query(UUID serviceId, UUID billerId, String amount, LocalDate date) {
        return new FeeQuery(serviceId, billerId, Money.egp(amount), date);
    }

    private static FeeRuleView fixed(UUID serviceId, String amount) {
        return new FeeRuleView(serviceId, FeeType.FIXED, Money.egp(amount), null, null, null, null, null);
    }

    /** Defaults from brief section 2.6, without internet so the "no default" case can be tested. */
    private static final class SectionTwoSixDefaults implements FeeDefaults {
        private final Map<BillerCategory, FeeStrategy> defaults = new EnumMap<>(BillerCategory.class);

        SectionTwoSixDefaults() {
            defaults.put(BillerCategory.ELECTRICITY, new FixedFee(Money.egp("2.50")));
            defaults.put(BillerCategory.WATER, new FixedFee(Money.egp("2.50")));
            defaults.put(BillerCategory.MOBILE, new PercentageFee(new BigDecimal("1.5"), Money.egp("1.00")));
        }

        @Override
        public Optional<FeeStrategy> forCategory(BillerCategory category) {
            return Optional.ofNullable(defaults.get(category));
        }

        @Override
        public BigDecimal agentCommissionPercent() {
            return new BigDecimal("40");
        }
    }

    private static final class InMemoryFeeRules implements FeeRuleRepository {
        private final Map<UUID, FeeRule> rules = new HashMap<>();

        @Override
        public Optional<FeeRule> findByServiceId(UUID serviceId) {
            return Optional.ofNullable(rules.get(serviceId));
        }

        @Override
        public List<FeeRule> findAll() {
            return List.copyOf(rules.values());
        }

        @Override
        public FeeRule save(FeeRule rule) {
            rules.put(rule.serviceId(), rule);
            return rule;
        }
    }

    private static final class InMemoryPromotions implements PromotionRepository {
        private final List<Promotion> promotions = new ArrayList<>();

        @Override
        public List<Promotion> findByBillerId(UUID billerId) {
            return promotions.stream().filter(promotion -> promotion.billerId().equals(billerId)).toList();
        }

        @Override
        public List<Promotion> findAll() {
            return List.copyOf(promotions);
        }

        @Override
        public Promotion save(Promotion promotion) {
            promotions.add(promotion);
            return promotion;
        }
    }

    private static final class RecordingAudit implements RecordAuditUseCase {
        private final List<RecordAuditCommand> records = new ArrayList<>();

        @Override
        public void record(RecordAuditCommand command) {
            records.add(command);
        }
    }

    private static final class FakeCatalog implements GetServiceDetailsUseCase {
        private final Map<UUID, ServiceView> services = new HashMap<>();

        void add(UUID serviceId, UUID billerId, BillerCategory category) {
            services.put(serviceId, new ServiceView(serviceId, billerId, "CODE", "service", category,
                    Money.egp("5.00"), Money.egp("10000.00"), true, List.of()));
        }

        @Override
        public ServiceView getService(UUID serviceId) {
            ServiceView view = services.get(serviceId);
            if (view == null) {
                throw new NotFoundException("Service", serviceId);
            }
            return view;
        }
    }
}
