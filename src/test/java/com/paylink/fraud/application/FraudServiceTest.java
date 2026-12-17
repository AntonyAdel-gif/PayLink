package com.paylink.fraud.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.fraud.domain.Limits;
import com.paylink.fraud.port.in.dto.FraudCheckRequest;
import com.paylink.fraud.port.in.dto.FraudDecision;
import com.paylink.fraud.port.in.dto.LimitsView;
import com.paylink.fraud.port.in.dto.UpdateLimitsCommand;
import com.paylink.fraud.port.out.LimitDefaults;
import com.paylink.fraud.port.out.LimitsRepository;
import com.paylink.wallet.port.in.BlockAccountUseCase;

/** Use cases of the Fraud Checks module, tested with in-memory fakes instead of a database. */
class FraudServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    private static final UUID CUSTOMER = UUID.randomUUID();
    private static final UUID ADMIN = UUID.randomUUID();

    private static final Limits SECTION_TWO_SIX = new Limits(Money.egp("5000.00"), Money.egp("30000.00"),
            Money.egp("5.00"), Money.egp("10000.00"), 5, Duration.ofSeconds(60), Duration.ofMinutes(10));

    private final InMemoryLimits saved = new InMemoryLimits();
    private final RecordingBlocks blocks = new RecordingBlocks();
    private final RecordingAudit audit = new RecordingAudit();
    private final FraudService fraud = new FraudService(saved, () -> SECTION_TWO_SIX, blocks,
            new FraudAuditTrail(audit));

    @Test
    void passesAPaymentWithinTheLimits() {
        assertThat(fraud.check(request("350.00", "0.00", 0, false))).isEqualTo(FraudDecision.pass());
    }

    @Test
    void rejectsWithTheRuleThatFailedAndItsReason() {
        FraudDecision decision = fraud.check(request("10500.00", "0.00", 0, false));

        assertThat(decision.passed()).isFalse();
        assertThat(decision.ruleCode()).isEqualTo("ABOVE_MAXIMUM_PAYMENT");
        assertThat(decision.reason()).isEqualTo("above the maximum single payment of 10,000.00 EGP");
        assertThat(blocks.blocked).isEmpty();
    }

    @Test
    void aVelocityBreachRejectsThePaymentAndBlocksTheAccountForTenMinutes() {
        // US-21 AC1: 5 payments in 60 seconds, then a 6th
        FraudDecision decision = fraud.check(request("100.00", "0.00", 5, false));

        assertThat(decision.passed()).isFalse();
        assertThat(decision.ruleCode()).isEqualTo("VELOCITY_EXCEEDED");
        assertThat(blocks.blocked).singleElement().satisfies(block -> {
            assertThat(block.userId()).isEqualTo(CUSTOMER);
            assertThat(block.until()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
            assertThat(block.reason()).contains("payments in 60 seconds");
            assertThat(block.actorId()).isNull();
        });
    }

    @Test
    void aBlockedAccountIsRejectedWithoutBlockingItAgain() {
        FraudDecision decision = fraud.check(request("100.00", "0.00", 5, true));

        assertThat(decision.ruleCode()).isEqualTo("ACCOUNT_BLOCKED");
        assertThat(blocks.blocked).isEmpty();
    }

    @Test
    void getLimitsReturnsTheConfiguredDefaultsWhenNoAdminChangedThem() {
        LimitsView limits = fraud.getLimits();

        assertThat(limits.basicDailyLimit()).isEqualTo(Money.egp("5000.00"));
        assertThat(limits.maxSinglePayment()).isEqualTo(Money.egp("10000.00"));
        assertThat(limits.velocityMaxPayments()).isEqualTo(5);
        assertThat(limits.velocityBlockDuration()).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    void theNextPaymentUsesTheLimitsAnAdminSaved() {
        // US-20 / FR-24: changed without redeploying
        fraud.updateLimits(new UpdateLimitsCommand(view("1000.00"), ADMIN));

        assertThat(fraud.getLimits().maxSinglePayment()).isEqualTo(Money.egp("1000.00"));
        assertThat(fraud.check(request("1500.00", "0.00", 0, false)).reason())
                .isEqualTo("above the maximum single payment of 1,000.00 EGP");
    }

    @Test
    void changingTheLimitsIsAuditedWithTheAdminAndTheOldAndNewValues() {
        fraud.updateLimits(new UpdateLimitsCommand(view("1000.00"), ADMIN));

        RecordAuditCommand record = audit.records.getFirst();
        assertThat(record.actorId()).isEqualTo(ADMIN);
        assertThat(record.actorRole()).isEqualTo("ADMIN");
        assertThat(record.action()).isEqualTo(AuditAction.LIMITS_CHANGED);
        assertThat(record.entityType()).isEqualTo("LIMITS");
        assertThat(record.reason()).contains("old: ", "10,000.00 EGP", "new: ", "1,000.00 EGP");
    }

    @Test
    void limitsThatMakeNoSenseAreRefusedAndNothingIsSaved() {
        LimitsView minAboveMax = new LimitsView(Money.egp("5000.00"), Money.egp("30000.00"), Money.egp("200.00"),
                Money.egp("100.00"), 5, Duration.ofSeconds(60), Duration.ofMinutes(10));

        assertThatThrownBy(() -> fraud.updateLimits(new UpdateLimitsCommand(minAboveMax, ADMIN)))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_LIMITS");
        assertThat(saved.limits).isEmpty();
        assertThat(audit.records).isEmpty();
    }

    private static FraudCheckRequest request(String amount, String paidToday, int paymentsInWindow,
            boolean blocked) {
        return new FraudCheckRequest(CUSTOMER, false, blocked, Money.egp(amount), Money.egp(paidToday),
                paymentsInWindow, NOW);
    }

    private static LimitsView view(String maxSinglePayment) {
        return new LimitsView(Money.egp("5000.00"), Money.egp("30000.00"), Money.egp("5.00"),
                Money.egp(maxSinglePayment), 5, Duration.ofSeconds(60), Duration.ofMinutes(10));
    }

    private static final class InMemoryLimits implements LimitsRepository {
        private Optional<Limits> limits = Optional.empty();

        @Override
        public Optional<Limits> find() {
            return limits;
        }

        @Override
        public Limits save(Limits newLimits) {
            limits = Optional.of(newLimits);
            return newLimits;
        }
    }

    private record Block(UUID userId, Instant until, String reason, UUID actorId) {
    }

    private static final class RecordingBlocks implements BlockAccountUseCase {
        private final List<Block> blocked = new ArrayList<>();

        @Override
        public void block(UUID userId, Instant until, String reason, UUID actorId) {
            blocked.add(new Block(userId, until, reason, actorId));
        }

        @Override
        public void unblock(UUID userId, UUID actorId) {
            throw new UnsupportedOperationException("the fraud check never unblocks");
        }
    }

    private static final class RecordingAudit implements RecordAuditUseCase {
        private final List<RecordAuditCommand> records = new ArrayList<>();

        @Override
        public void record(RecordAuditCommand command) {
            records.add(command);
        }
    }
}
