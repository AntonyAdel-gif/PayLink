package com.paylink.payment.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.fees.port.in.CalculateFeeUseCase;
import com.paylink.fees.port.in.dto.FeeQuery;
import com.paylink.fraud.port.in.CheckFraudUseCase;
import com.paylink.fraud.port.in.dto.FraudCheckRequest;
import com.paylink.fraud.port.in.dto.FraudDecision;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentOrder;
import com.paylink.payment.port.in.dto.PayBillCommand;
import com.paylink.payment.port.out.PaymentEventPublisher;
import com.paylink.payment.port.out.PaymentRepository;
import com.paylink.payment.port.out.PaymentTimings;
import com.paylink.wallet.port.in.GetAccountUseCase;
import com.paylink.wallet.port.in.HoldFundsUseCase;
import com.paylink.wallet.port.in.dto.AccountView;
import com.paylink.wallet.port.in.dto.HoldFundsCommand;
import com.paylink.wallet.port.in.dto.HoldResult;
import com.paylink.wallet.port.in.dto.UserRole;

/**
 * TX-1 of a payment: create it, run the limits and fraud checks, hold the money and mark it SentToBiller,
 * in one transaction. The biller is called only after this commits, so no database lock is held while
 * waiting for the biller.
 *
 * <p>The wallet hold locks the wallet row (hard case 4). If anything fails, nothing is saved.
 */
@Component
class PaymentInitiation {

    private final PaymentRepository payments;
    private final GetAccountUseCase accounts;
    private final CalculateFeeUseCase fees;
    private final CheckFraudUseCase fraud;
    private final HoldFundsUseCase holds;
    private final PaymentEventPublisher events;
    private final PaymentTimings timings;
    private final Clock clock;

    PaymentInitiation(PaymentRepository payments, GetAccountUseCase accounts, CalculateFeeUseCase fees,
            CheckFraudUseCase fraud, HoldFundsUseCase holds, PaymentEventPublisher events, PaymentTimings timings,
            Clock clock) {
        this.payments = payments;
        this.accounts = accounts;
        this.fees = fees;
        this.fraud = fraud;
        this.holds = holds;
        this.events = events;
        this.timings = timings;
        this.clock = clock;
    }

    /**
     * @return the payment, now SentToBiller, or Rejected with a reason
     * @throws com.paylink.payment.port.out.DuplicatePaymentException if the same key was saved at the same time
     */
    @Transactional
    public Payment start(PayBillCommand command, String idempotencyKey, ServiceView service) {
        Instant now = clock.instant();
        AccountView payer = payerAccount(command.payerUserId());
        String accountRef = BillerInput.accountRef(service, command.fields());
        Money fee = fees.calculateFee(new FeeQuery(service.id(), service.billerId(), command.amount(),
                LocalDate.now(clock)));

        // Counted before this payment is saved: the history the fraud rules judge this attempt against.
        Money paidToday = payments.sumDailyLimitAmountSince(payer.userId(), startOfToday());
        int attemptsInWindow = payments.countAttemptsSince(payer.userId(), now.minus(timings.velocityWindow()));

        PaymentOrder order = new PaymentOrder(PaymentReferences.next(), idempotencyKey, payer.userId(),
                payer.walletId(), payer.role() == UserRole.AGENT, service.id(), service.billerCode(), accountRef,
                command.fields(), command.amount(), fee);
        Payment payment = Payment.initiate(UUID.randomUUID(), order, now);
        payments.insert(payment);

        String rejection = serviceLimitViolation(service, command.amount());
        if (rejection == null) {
            FraudDecision decision = fraud.check(new FraudCheckRequest(payer.userId(), payer.verified(),
                    payer.blocked(), command.amount(), paidToday, attemptsInWindow, now));
            rejection = decision.passed() ? null : decision.reason();
        }
        if (rejection == null) {
            HoldResult hold = holds.hold(new HoldFundsCommand(payer.walletId(), order.reference(), order.total(),
                    payer.userId()));
            if (hold.placed()) {
                payment.holdFunds(hold.holdId(), now);
                payment.sendToBiller(now);
            } else {
                rejection = hold.rejectionReason();
            }
        }
        if (rejection != null) {
            payment.reject(rejection, now);
            events.publish(PaymentEvents.rejected(payment, now));
        }
        payments.save(payment);
        return payment;
    }

    private AccountView payerAccount(UUID userId) {
        AccountView account = accounts.getAccount(userId);
        boolean payer = account.role() == UserRole.CUSTOMER || account.role() == UserRole.AGENT;
        if (!payer || account.walletId() == null) {
            throw new DomainException("NOT_A_PAYER", "Only customers and agents can pay bills");
        }
        return account;
    }

    /** The service's own amount limits (catalog), checked before the fraud chain (ambiguity 2). */
    private static String serviceLimitViolation(ServiceView service, Money amount) {
        if (service.minAmount() != null && amount.isLessThan(service.minAmount())) {
            return "below the minimum of " + format(service.minAmount()) + " for " + service.name();
        }
        if (service.maxAmount() != null && amount.isGreaterThan(service.maxAmount())) {
            return "above the maximum of " + format(service.maxAmount()) + " for " + service.name();
        }
        return null;
    }

    private static String format(Money money) {
        return String.format(Locale.ROOT, "%,.2f %s", money.amount(), money.currency());
    }

    private Instant startOfToday() {
        return LocalDate.now(clock).atStartOfDay(clock.getZone()).toInstant();
    }
}
