package com.paylink.payment.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import com.paylink.catalog.port.in.GetServiceDetailsUseCase;
import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.catalog.port.in.dto.RequiredFieldView;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.fees.port.in.CalculateCommissionUseCase;
import com.paylink.fees.port.in.CalculateFeeUseCase;
import com.paylink.fraud.port.in.CheckFraudUseCase;
import com.paylink.fraud.port.in.dto.FraudCheckRequest;
import com.paylink.fraud.port.in.dto.FraudDecision;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.out.BillerCallbackLog;
import com.paylink.payment.port.out.DuplicatePaymentException;
import com.paylink.payment.port.out.PaymentEventPublisher;
import com.paylink.payment.port.out.PaymentRepository;
import com.paylink.payment.port.out.PaymentTimings;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryException;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerGatewayProvider;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;
import com.paylink.wallet.port.in.CaptureHoldUseCase;
import com.paylink.wallet.port.in.GetAccountUseCase;
import com.paylink.wallet.port.in.HoldFundsUseCase;
import com.paylink.wallet.port.in.PayCommissionUseCase;
import com.paylink.wallet.port.in.ReleaseHoldUseCase;
import com.paylink.wallet.port.in.dto.AccountView;
import com.paylink.wallet.port.in.dto.CaptureHoldCommand;
import com.paylink.wallet.port.in.dto.HoldFundsCommand;
import com.paylink.wallet.port.in.dto.HoldResult;
import com.paylink.wallet.port.in.dto.PayCommissionCommand;
import com.paylink.wallet.port.in.dto.ReleaseHoldCommand;
import com.paylink.wallet.port.in.dto.UserRole;

/**
 * Payment's application services wired to in-memory fakes of every port, so the payment flow is tested without
 * Spring, a database or a biller. The fake wallet keeps an available balance, like the real one.
 */
final class PaymentFixture {

    static final Instant START = Instant.parse("2026-12-03T10:00:00Z");
    static final UUID CUSTOMER = UUID.fromString("00000000-0000-0000-0000-00000000c001");
    static final UUID CUSTOMER_WALLET = UUID.fromString("00000000-0000-0000-0000-00000000b001");
    static final UUID AGENT = UUID.fromString("00000000-0000-0000-0000-00000000a003");
    static final UUID AGENT_WALLET = UUID.fromString("00000000-0000-0000-0000-00000000b003");
    static final UUID ADMIN = UUID.fromString("00000000-0000-0000-0000-00000000a001");
    static final UUID ELECTRICITY = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    static final UUID ELECTROCO = UUID.fromString("00000000-0000-0000-0000-0000000000e0");
    static final Money FEE = Money.egp("2.50");

    final MutableClock clock = new MutableClock(START);
    final InMemoryPayments payments = new InMemoryPayments();
    final InMemoryCallbackLog callbacks = new InMemoryCallbackLog();
    final FakeWallet wallet = new FakeWallet();
    final FakeBiller biller = new FakeBiller("ELECTROCO");
    final List<PaymentIntegrationEvent> events = new ArrayList<>();
    final List<FraudCheckRequest> fraudRequests = new ArrayList<>();
    final Map<UUID, AccountView> accounts = new HashMap<>();
    ServiceView service = electricity(true);
    Function<FraudCheckRequest, FraudDecision> fraudRule = r -> FraudDecision.pass();

    final PaymentTimings timings = new PaymentTimings() {
        @Override
        public List<Duration> unknownRequeryDelays() {
            return List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15));
        }

        @Override
        public Duration velocityWindow() {
            return Duration.ofSeconds(60);
        }
    };

    final PaymentCompletionService completion;
    final PaymentService paymentService;
    final RequeryService requery;

    PaymentFixture() {
        accounts.put(CUSTOMER, new AccountView(CUSTOMER, "Sara", "01000000100", UserRole.CUSTOMER, false, false,
                null, CUSTOMER_WALLET));
        accounts.put(AGENT, new AccountView(AGENT, "Agent", "01000000003", UserRole.AGENT, false, false, null,
                AGENT_WALLET));
        accounts.put(ADMIN, new AccountView(ADMIN, "Admin", "01000000001", UserRole.ADMIN, false, false, null,
                null));
        wallet.balances.put(CUSTOMER_WALLET, Money.egp("1000.00"));
        wallet.balances.put(AGENT_WALLET, Money.egp("1000.00"));

        GetAccountUseCase accountLookup = id -> Optional.ofNullable(accounts.get(id))
                .orElseThrow(() -> new NotFoundException("User", id));
        GetServiceDetailsUseCase catalog = id -> {
            if (!service.id().equals(id)) {
                throw new NotFoundException("Service", id);
            }
            return service;
        };
        CalculateFeeUseCase fees = query -> FEE;
        CalculateCommissionUseCase commission = fee -> fee.percentage(BigDecimal.valueOf(40));
        CheckFraudUseCase fraud = request -> {
            fraudRequests.add(request);
            return fraudRule.apply(request);
        };
        PaymentEventPublisher publisher = events::add;
        BillerGatewayProvider provider = code -> {
            if (!biller.billerCode().equals(code)) {
                throw new DomainException("BILLER_NOT_SUPPORTED", "no adapter for " + code);
            }
            return biller;
        };

        completion = new PaymentCompletionService(payments, callbacks, wallet, wallet, wallet, commission, publisher,
                timings, clock);
        PaymentInitiation initiation = new PaymentInitiation(payments, accountLookup, fees, fraud, wallet, publisher,
                timings, clock);
        paymentService = new PaymentService(payments, catalog, fees, provider, initiation, completion);
        requery = new RequeryService(payments, provider, completion, clock);
    }

    static ServiceView electricity(boolean active) {
        return new ServiceView(ELECTRICITY, ELECTROCO, "ELECTROCO", "Electricity", BillerCategory.ELECTRICITY,
                Money.egp("5.00"), Money.egp("10000.00"), active,
                List.of(new RequiredFieldView("meterNumber", "Meter number", "STRING", true)));
    }

    Money available(UUID walletId) {
        return wallet.balances.get(walletId);
    }

    @SuppressWarnings("unchecked")
    <T extends PaymentIntegrationEvent> List<T> events(Class<T> type) {
        return (List<T>) events.stream().filter(type::isInstance).toList();
    }

    /** A clock the test moves forward. */
    static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    /** Payments kept in a map; enforces the payer + key uniqueness like the database does. */
    static final class InMemoryPayments implements PaymentRepository {

        final Map<String, Payment> byReference = new HashMap<>();
        boolean simulateConcurrentDuplicate;

        @Override
        public void insert(Payment payment) {
            if (simulateConcurrentDuplicate
                    || findByPayerAndIdempotencyKey(payment.getOrder().payerUserId(),
                            payment.getOrder().idempotencyKey()).isPresent()) {
                throw new DuplicatePaymentException(payment.getOrder().idempotencyKey(), null);
            }
            byReference.put(payment.getReference(), payment);
        }

        @Override
        public void save(Payment payment) {
            byReference.put(payment.getReference(), payment);
        }

        @Override
        public Optional<Payment> findByReference(String reference) {
            return Optional.ofNullable(byReference.get(reference));
        }

        @Override
        public Optional<Payment> findByReferenceForUpdate(String reference) {
            return findByReference(reference);
        }

        @Override
        public Optional<Payment> findByPayerAndIdempotencyKey(UUID payerUserId, String idempotencyKey) {
            return byReference.values().stream()
                    .filter(p -> p.getOrder().payerUserId().equals(payerUserId)
                            && p.getOrder().idempotencyKey().equals(idempotencyKey))
                    .findFirst();
        }

        @Override
        public Money sumDailyLimitAmountSince(UUID payerUserId, Instant since) {
            return byReference.values().stream()
                    .filter(p -> p.getOrder().payerUserId().equals(payerUserId) && !p.getCreatedAt().isBefore(since)
                            && p.getStatus().countsTowardDailyLimit())
                    .map(p -> p.getOrder().amount()).reduce(Money.ZERO, Money::add);
        }

        @Override
        public int countAttemptsSince(UUID payerUserId, Instant since) {
            return (int) byReference.values().stream()
                    .filter(p -> p.getOrder().payerUserId().equals(payerUserId) && !p.getCreatedAt().isBefore(since))
                    .count();
        }

        @Override
        public List<Payment> findDueForRequery(Instant now, int limit) {
            return byReference.values().stream()
                    .filter(p -> p.getStatus() == PaymentStatus.UNKNOWN && p.getNextRequeryAt() != null
                            && !p.getNextRequeryAt().isAfter(now))
                    .sorted(Comparator.comparing(Payment::getNextRequeryAt)).limit(limit).toList();
        }

        Payment only() {
            if (byReference.size() != 1) {
                throw new IllegalStateException("expected one payment, found " + byReference.size());
            }
            return byReference.values().iterator().next();
        }
    }

    static final class InMemoryCallbackLog implements BillerCallbackLog {

        private final Set<String> seen = new HashSet<>();

        @Override
        public boolean recordIfNew(String billerCode, String callbackId, String paymentReference,
                Instant receivedAt) {
            return seen.add(billerCode + "/" + callbackId);
        }
    }

    /** The wallet's money moves, with an available balance per wallet. */
    static final class FakeWallet implements HoldFundsUseCase, CaptureHoldUseCase, ReleaseHoldUseCase,
            PayCommissionUseCase {

        final Map<UUID, Money> balances = new HashMap<>();
        final Map<UUID, HoldFundsCommand> activeHolds = new HashMap<>();
        final List<HoldFundsCommand> holds = new ArrayList<>();
        final List<CaptureHoldCommand> captures = new ArrayList<>();
        final List<ReleaseHoldCommand> releases = new ArrayList<>();
        final List<PayCommissionCommand> commissions = new ArrayList<>();

        @Override
        public HoldResult hold(HoldFundsCommand command) {
            Money available = balances.get(command.walletId());
            if (available.isLessThan(command.amount())) {
                return HoldResult.insufficientFunds(available);
            }
            UUID holdId = UUID.randomUUID();
            balances.put(command.walletId(), available.subtract(command.amount()));
            activeHolds.put(holdId, command);
            holds.add(command);
            return HoldResult.placed(holdId, balances.get(command.walletId()));
        }

        @Override
        public void capture(CaptureHoldCommand command) {
            if (activeHolds.remove(command.holdId()) == null) {
                throw new DomainException("HOLD_NOT_ACTIVE", "hold not active");
            }
            captures.add(command);
        }

        @Override
        public void release(ReleaseHoldCommand command) {
            HoldFundsCommand hold = activeHolds.remove(command.holdId());
            if (hold == null) {
                throw new DomainException("HOLD_NOT_ACTIVE", "hold not active");
            }
            balances.put(hold.walletId(), balances.get(hold.walletId()).add(hold.amount()));
            releases.add(command);
        }

        @Override
        public void payCommission(PayCommissionCommand command) {
            balances.put(command.agentWalletId(), balances.get(command.agentWalletId()).add(command.commission()));
            commissions.add(command);
        }
    }

    /** A biller that answers what the test tells it to, and records every call. */
    static final class FakeBiller implements BillerGateway {

        private final String code;
        BillerResult payAnswer = BillerResult.paid("ELC-1");
        BillerResult statusAnswer = BillerResult.timeout();
        BillInfo bill = new BillInfo("12345678", "Sara Ahmed", Money.egp("350.00"), "B-1");
        final List<BillerPaymentRequest> paid = new ArrayList<>();
        final List<String> queried = new ArrayList<>();

        FakeBiller(String code) {
            this.code = code;
        }

        @Override
        public String billerCode() {
            return code;
        }

        @Override
        public BillInfo inquire(BillInquiryRequest request) {
            if (bill == null) {
                throw BillInquiryException.notFound(code, request.fields().get("meterNumber"));
            }
            return bill;
        }

        @Override
        public BillerResult pay(BillerPaymentRequest request) {
            paid.add(request);
            if (payAnswer == null) {
                throw new IllegalStateException("connection reset");
            }
            return payAnswer;
        }

        @Override
        public BillerResult queryStatus(String paymentReference) {
            queried.add(paymentReference);
            return statusAnswer;
        }
    }
}
