package com.paylink.wallet.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.wallet.domain.Balance;
import com.paylink.wallet.domain.Hold;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.LedgerEntryType;
import com.paylink.wallet.domain.Role;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.domain.WalletOwnerType;
import com.paylink.wallet.port.in.CaptureHoldUseCase;
import com.paylink.wallet.port.in.GetTransactionHistoryUseCase;
import com.paylink.wallet.port.in.GetWalletBalanceUseCase;
import com.paylink.wallet.port.in.HoldFundsUseCase;
import com.paylink.wallet.port.in.PayCommissionUseCase;
import com.paylink.wallet.port.in.ReleaseHoldUseCase;
import com.paylink.wallet.port.in.TopUpWalletUseCase;
import com.paylink.wallet.port.in.dto.BalanceView;
import com.paylink.wallet.port.in.dto.CaptureHoldCommand;
import com.paylink.wallet.port.in.dto.HoldFundsCommand;
import com.paylink.wallet.port.in.dto.HoldResult;
import com.paylink.wallet.port.in.dto.LedgerEntryView;
import com.paylink.wallet.port.in.dto.PayCommissionCommand;
import com.paylink.wallet.port.in.dto.ReleaseHoldCommand;
import com.paylink.wallet.port.in.dto.TopUpCommand;
import com.paylink.wallet.port.in.dto.TopUpSource;
import com.paylink.wallet.port.out.CardGateway;
import com.paylink.wallet.port.out.HoldRepository;
import com.paylink.wallet.port.out.LedgerRepository;
import com.paylink.wallet.port.out.UserAccountRepository;
import com.paylink.wallet.port.out.WalletRepository;

/**
 * Money in the wallet: balance and history (FR-3), top-up (FR-4), hold, capture and release (FR-12) and agent
 * commission (FR-17). Every change is a new ledger entry (FR-5) plus an audit record (FR-25), in one transaction.
 *
 * <p>Hold, capture, release and commission are called by Payment Processing and join its transaction.
 */
@Service
public class WalletService implements GetWalletBalanceUseCase, GetTransactionHistoryUseCase, TopUpWalletUseCase,
        HoldFundsUseCase, CaptureHoldUseCase, ReleaseHoldUseCase, PayCommissionUseCase {

    static final int MAX_PAGE_SIZE = 100;
    static final String SOURCE_PAYMENT = "PAYMENT";

    private final WalletRepository wallets;
    private final LedgerRepository ledger;
    private final HoldRepository holds;
    private final UserAccountRepository users;
    private final CardGateway cardGateway;
    private final WalletAuditTrail audit;
    private final Clock clock;

    public WalletService(WalletRepository wallets, LedgerRepository ledger, HoldRepository holds,
            UserAccountRepository users, CardGateway cardGateway, WalletAuditTrail audit, Clock clock) {
        this.wallets = wallets;
        this.ledger = ledger;
        this.holds = holds;
        this.users = users;
        this.cardGateway = cardGateway;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public BalanceView getBalance(UUID walletId) {
        loadWallet(walletId);
        return toView(walletId, balanceOf(walletId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntryView> getHistory(UUID walletId, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE);
        }
        loadWallet(walletId);
        return ledger.findByWallet(walletId, page, size).stream()
                .map(e -> new LedgerEntryView(e.id(), e.type().name(), e.amount(), e.paymentReference(), e.reason(),
                        e.createdAt()))
                .toList();
    }

    @Override
    @Transactional
    public BalanceView topUp(TopUpCommand command) {
        requirePositive(command.amount(), "TOPUP_AMOUNT_NOT_POSITIVE", "A top-up must be greater than 0.00");
        if (command.source() == null || command.actorId() == null) {
            throw new IllegalArgumentException("source and actorId are required");
        }
        Wallet wallet = loadWallet(command.walletId());
        if (wallet.isSystem()) {
            throw new DomainException("SYSTEM_WALLET", "The fee-income wallet cannot be topped up");
        }
        String reason;
        if (command.source() == TopUpSource.AGENT_CASH) {
            requireAgent(command.actorId());
            reason = "Cash top-up by agent " + command.actorId();
        } else {
            chargeCard(command.cardNumber(), command.amount());
            reason = "Top-up by card";
        }
        Instant now = clock.instant();
        ledger.append(LedgerEntry.of(wallet.id(), LedgerEntryType.TOPUP, command.amount(), null, null,
                command.source().name(), reason, command.actorId(), now));
        audit.record(command.actorId(), AuditAction.WALLET_TOPUP, WalletAuditTrail.ENTITY_WALLET, wallet.id(),
                command.amount(), reason);
        return toView(wallet.id(), balanceOf(wallet.id()));
    }

    @Override
    @Transactional
    public HoldResult hold(HoldFundsCommand command) {
        requirePositive(command.amount(), "HOLD_AMOUNT_NOT_POSITIVE", "A hold must be greater than 0.00");
        requireReference(command.paymentReference());
        Wallet wallet = wallets.findByIdForUpdate(command.walletId())
                .orElseThrow(() -> new NotFoundException("Wallet", command.walletId()));
        if (wallet.isSystem()) {
            throw new DomainException("SYSTEM_WALLET", "Payments cannot be made from the fee-income wallet");
        }
        Money available = ledger.sumByWallet(wallet.id());

        Hold existing = holds.findByPaymentReference(command.paymentReference()).orElse(null);
        if (existing != null) {
            return sameHoldAgain(existing, command, available);
        }
        if (available.isLessThan(command.amount())) {
            return HoldResult.insufficientFunds(available);
        }

        Instant now = clock.instant();
        Hold hold = Hold.place(wallet.id(), command.paymentReference(), command.amount(), now);
        holds.save(hold);
        String reason = "Hold for payment " + command.paymentReference();
        ledger.append(LedgerEntry.of(wallet.id(), LedgerEntryType.HOLD, command.amount(), hold.getId(),
                command.paymentReference(), SOURCE_PAYMENT, reason, command.actorId(), now));
        audit.record(command.actorId(), AuditAction.HOLD_PLACED, WalletAuditTrail.ENTITY_PAYMENT,
                command.paymentReference(), command.amount(), reason);
        return HoldResult.placed(hold.getId(), available.subtract(command.amount()));
    }

    @Override
    @Transactional
    public void capture(CaptureHoldCommand command) {
        Money fee = command.fee();
        if (fee == null || fee.isNegative()) {
            throw new IllegalArgumentException("fee is required and cannot be negative");
        }
        Hold hold = loadHoldForUpdate(command.holdId(), command.paymentReference());
        if (fee.isGreaterThan(hold.getAmount())) {
            throw new DomainException("FEE_ABOVE_HOLD", "The fee cannot be more than the held amount");
        }
        Instant now = clock.instant();
        hold.capture(now);
        holds.save(hold);
        audit.record(command.actorId(), AuditAction.HOLD_CAPTURED, WalletAuditTrail.ENTITY_PAYMENT,
                hold.getPaymentReference(), hold.getAmount(),
                "Biller confirmed payment " + hold.getPaymentReference() + "; hold is the final charge");
        if (fee.isZero()) {
            return;
        }
        String reason = "Service fee for payment " + hold.getPaymentReference();
        ledger.append(LedgerEntry.of(wallets.getSystemWallet().id(), LedgerEntryType.FEE_INCOME, fee, hold.getId(),
                hold.getPaymentReference(), SOURCE_PAYMENT, reason, command.actorId(), now));
        audit.record(command.actorId(), AuditAction.FEE_INCOME, WalletAuditTrail.ENTITY_PAYMENT,
                hold.getPaymentReference(), fee, reason);
    }

    @Override
    @Transactional
    public void release(ReleaseHoldCommand command) {
        Hold hold = loadHoldForUpdate(command.holdId(), command.paymentReference());
        Instant now = clock.instant();
        hold.release(now);
        holds.save(hold);
        String reason = command.reason() == null || command.reason().isBlank()
                ? "Payment " + hold.getPaymentReference() + " failed"
                : command.reason();
        ledger.append(LedgerEntry.of(hold.getWalletId(), LedgerEntryType.HOLD_RELEASE, hold.getAmount(),
                hold.getId(), hold.getPaymentReference(), SOURCE_PAYMENT, reason, command.actorId(), now));
        audit.record(command.actorId(), AuditAction.HOLD_RELEASED, WalletAuditTrail.ENTITY_PAYMENT,
                hold.getPaymentReference(), hold.getAmount(), reason);
    }

    @Override
    @Transactional
    public void payCommission(PayCommissionCommand command) {
        Money commission = command.commission();
        if (commission == null || commission.isNegative()) {
            throw new IllegalArgumentException("commission is required and cannot be negative");
        }
        requireReference(command.paymentReference());
        if (commission.isZero()) {
            return; // e.g. a promotion made the fee 0.00, so 40 % of it is 0.00 too
        }
        Wallet agentWallet = loadWallet(command.agentWalletId());
        if (agentWallet.ownerType() != WalletOwnerType.AGENT) {
            throw new DomainException("NOT_AN_AGENT_WALLET", "Commission is paid only to an agent's wallet");
        }
        if (ledger.existsByPaymentReferenceAndType(command.paymentReference(), LedgerEntryType.COMMISSION)) {
            throw new DomainException("COMMISSION_ALREADY_PAID",
                    "Commission for payment " + command.paymentReference() + " was already paid");
        }
        Instant now = clock.instant();
        String reason = "Agent commission for payment " + command.paymentReference();
        ledger.append(LedgerEntry.of(wallets.getSystemWallet().id(), LedgerEntryType.COMMISSION_PAID, commission,
                null, command.paymentReference(), SOURCE_PAYMENT, reason, command.actorId(), now));
        ledger.append(LedgerEntry.of(agentWallet.id(), LedgerEntryType.COMMISSION, commission, null,
                command.paymentReference(), SOURCE_PAYMENT, reason, command.actorId(), now));
        audit.record(command.actorId(), AuditAction.COMMISSION_PAID, WalletAuditTrail.ENTITY_PAYMENT,
                command.paymentReference(), commission, reason);
    }

    private HoldResult sameHoldAgain(Hold existing, HoldFundsCommand command, Money available) {
        boolean sameRequest = existing.isActive()
                && existing.getWalletId().equals(command.walletId())
                && existing.getAmount().equals(command.amount());
        if (!sameRequest) {
            throw new DomainException("DUPLICATE_HOLD",
                    "Payment " + command.paymentReference() + " already has a hold");
        }
        return HoldResult.placed(existing.getId(), available); // a retry of the same request: nothing moves twice
    }

    private void chargeCard(String cardNumber, Money amount) {
        if (cardNumber == null || cardNumber.isBlank()) {
            throw new IllegalArgumentException("cardNumber is required for a CARD top-up");
        }
        if (!cardGateway.charge(cardNumber, amount)) {
            throw new DomainException("CARD_DECLINED", "card declined");
        }
    }

    private void requireAgent(UUID actorId) {
        boolean isAgent = users.findById(actorId).map(u -> u.getRole() == Role.AGENT).orElse(false);
        if (!isAgent) {
            throw new DomainException("NOT_AN_AGENT", "Only an agent can submit a cash top-up");
        }
    }

    private Wallet loadWallet(UUID walletId) {
        return wallets.findById(walletId).orElseThrow(() -> new NotFoundException("Wallet", walletId));
    }

    private Hold loadHoldForUpdate(UUID holdId, String paymentReference) {
        Hold hold = holds.findByIdForUpdate(holdId).orElseThrow(() -> new NotFoundException("Hold", holdId));
        hold.checkBelongsTo(paymentReference);
        return hold;
    }

    private Balance balanceOf(UUID walletId) {
        return new Balance(ledger.sumByWallet(walletId), holds.sumActiveByWallet(walletId));
    }

    private static BalanceView toView(UUID walletId, Balance balance) {
        return new BalanceView(walletId, balance.available(), balance.held(), balance.total());
    }

    private static void requirePositive(Money amount, String code, String message) {
        if (amount == null || !amount.isGreaterThan(Money.ZERO)) {
            throw new DomainException(code, message);
        }
    }

    private static void requireReference(String paymentReference) {
        if (paymentReference == null || paymentReference.isBlank()) {
            throw new IllegalArgumentException("paymentReference is required");
        }
    }
}
