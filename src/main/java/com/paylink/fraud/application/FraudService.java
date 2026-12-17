package com.paylink.fraud.application;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.fraud.domain.FraudChain;
import com.paylink.fraud.domain.FraudResult;
import com.paylink.fraud.domain.Limits;
import com.paylink.fraud.domain.PaymentAttempt;
import com.paylink.fraud.port.in.CheckFraudUseCase;
import com.paylink.fraud.port.in.ManageLimitsUseCase;
import com.paylink.fraud.port.in.dto.FraudCheckRequest;
import com.paylink.fraud.port.in.dto.FraudDecision;
import com.paylink.fraud.port.in.dto.LimitsView;
import com.paylink.fraud.port.in.dto.UpdateLimitsCommand;
import com.paylink.fraud.port.out.LimitDefaults;
import com.paylink.fraud.port.out.LimitsRepository;
import com.paylink.wallet.port.in.BlockAccountUseCase;

/**
 * The Fraud Checks use cases (FR-18, FR-19, FR-24).
 *
 * <p>Each payment runs through the fraud chain with the current limits: the ones an admin saved, or else the
 * configured defaults. A velocity breach also blocks the payer's account through the Wallet module. The check
 * joins Payment's transaction, so the block and the rejected payment are saved together.
 */
@Service
public class FraudService implements CheckFraudUseCase, ManageLimitsUseCase {

    private final LimitsRepository savedLimits;
    private final LimitDefaults defaults;
    private final BlockAccountUseCase accounts;
    private final FraudAuditTrail audit;
    private final FraudChain chain = FraudChain.standard();

    FraudService(LimitsRepository savedLimits, LimitDefaults defaults, BlockAccountUseCase accounts,
            FraudAuditTrail audit) {
        this.savedLimits = savedLimits;
        this.defaults = defaults;
        this.accounts = accounts;
        this.audit = audit;
    }

    @Override
    @Transactional
    public FraudDecision check(FraudCheckRequest request) {
        Objects.requireNonNull(request, "request");
        FraudResult result = chain.evaluate(new PaymentAttempt(request.userId(), request.verifiedAccount(),
                request.blocked(), request.amount(), request.paidToday(), request.paymentsInWindow(), request.now()),
                current());
        if (result.passed()) {
            return FraudDecision.pass();
        }
        if (result.blockUntil() != null) {
            // actor null: the system blocks the account, not a person
            accounts.block(request.userId(), result.blockUntil(), result.reason(), null);
        }
        return FraudDecision.reject(result.ruleCode(), result.reason());
    }

    @Override
    @Transactional(readOnly = true)
    public LimitsView getLimits() {
        return toView(current());
    }

    @Override
    @Transactional
    public LimitsView updateLimits(UpdateLimitsCommand command) {
        Objects.requireNonNull(command, "command");
        Limits next = toLimits(Objects.requireNonNull(command.limits(), "limits"));
        Limits old = current();
        Limits saved = savedLimits.save(next);
        audit.limitsChanged(command.actorId(), "old: " + old.describe() + "; new: " + saved.describe());
        return toView(saved);
    }

    private Limits current() {
        return savedLimits.find().orElseGet(defaults::defaults);
    }

    private static Limits toLimits(LimitsView view) {
        return new Limits(view.basicDailyLimit(), view.verifiedDailyLimit(), view.minSinglePayment(),
                view.maxSinglePayment(), view.velocityMaxPayments(), view.velocityWindow(),
                view.velocityBlockDuration());
    }

    private static LimitsView toView(Limits limits) {
        return new LimitsView(limits.basicDailyLimit(), limits.verifiedDailyLimit(), limits.minSinglePayment(),
                limits.maxSinglePayment(), limits.velocityMaxPayments(), limits.velocityWindow(),
                limits.velocityBlockDuration());
    }
}
