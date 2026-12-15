package com.paylink.wallet.application;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.NotFoundException;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.LedgerEntryType;
import com.paylink.wallet.domain.RefundRequest;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.port.in.DecideRefundUseCase;
import com.paylink.wallet.port.in.RequestRefundUseCase;
import com.paylink.wallet.port.in.dto.RefundRequestView;
import com.paylink.wallet.port.in.dto.RequestRefundCommand;
import com.paylink.wallet.port.out.LedgerRepository;
import com.paylink.wallet.port.out.RefundRequestRepository;
import com.paylink.wallet.port.out.WalletRepository;

/**
 * FR-27: refunds of completed payments. Payment Processing checks the payment and calls {@link #request}; support
 * approves or rejects. Approval writes a compensating REFUND ledger entry; the payment stays Completed.
 */
@Service
public class RefundService implements RequestRefundUseCase, DecideRefundUseCase {

    static final String SOURCE_REFUND = "REFUND";

    private final RefundRequestRepository refundRequests;
    private final WalletRepository wallets;
    private final LedgerRepository ledger;
    private final WalletAuditTrail audit;
    private final Clock clock;

    public RefundService(RefundRequestRepository refundRequests, WalletRepository wallets, LedgerRepository ledger,
            WalletAuditTrail audit, Clock clock) {
        this.refundRequests = refundRequests;
        this.wallets = wallets;
        this.ledger = ledger;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RefundRequestView request(RequestRefundCommand command) {
        Wallet wallet = wallets.findById(command.walletId())
                .orElseThrow(() -> new NotFoundException("Wallet", command.walletId()));
        if (!command.customerId().equals(wallet.ownerUserId())) {
            throw new DomainException("WALLET_NOT_OWNED", "The wallet does not belong to this customer");
        }
        if (refundRequests.existsByPaymentReference(command.paymentReference())) {
            throw new DomainException("REFUND_ALREADY_REQUESTED",
                    "A refund was already requested for payment " + command.paymentReference());
        }
        RefundRequest request = RefundRequest.open(command.customerId(), wallet.id(), command.paymentReference(),
                command.amount(), command.reason(), clock.instant());
        refundRequests.save(request);
        audit.record(command.customerId(), AuditAction.REFUND_REQUESTED, WalletAuditTrail.ENTITY_REFUND_REQUEST,
                request.getId(), request.getAmount(), "Refund requested for payment " + request.getPaymentReference()
                        + reasonSuffix(command.reason()));
        return toView(request);
    }

    @Override
    @Transactional
    public RefundRequestView approve(UUID refundRequestId, UUID supportId) {
        RefundRequest request = load(refundRequestId);
        Instant now = clock.instant();
        request.approve(supportId, now);
        refundRequests.save(request);
        String reason = "Refund approved for payment " + request.getPaymentReference();
        ledger.append(LedgerEntry.of(request.getWalletId(), LedgerEntryType.REFUND, request.getAmount(), null,
                request.getPaymentReference(), SOURCE_REFUND, reason, supportId, now));
        audit.record(supportId, AuditAction.REFUND_DECIDED, WalletAuditTrail.ENTITY_REFUND_REQUEST,
                request.getId(), null, "Approved");
        audit.record(supportId, AuditAction.REFUND, WalletAuditTrail.ENTITY_WALLET, request.getWalletId(),
                request.getAmount(), reason);
        return toView(request);
    }

    @Override
    @Transactional
    public RefundRequestView reject(UUID refundRequestId, UUID supportId, String reason) {
        RefundRequest request = load(refundRequestId);
        request.reject(supportId, reason, clock.instant());
        refundRequests.save(request);
        audit.record(supportId, AuditAction.REFUND_DECIDED, WalletAuditTrail.ENTITY_REFUND_REQUEST,
                request.getId(), null, "Rejected: " + reason);
        return toView(request);
    }

    private RefundRequest load(UUID id) {
        return refundRequests.findById(id).orElseThrow(() -> new NotFoundException("Refund request", id));
    }

    private static String reasonSuffix(String reason) {
        return reason == null || reason.isBlank() ? "" : ": " + reason;
    }

    private static RefundRequestView toView(RefundRequest r) {
        return new RefundRequestView(r.getId(), r.getPaymentReference(), r.getAmount(), r.getStatus().name(),
                r.getRequestedAt(), r.getDecidedAt());
    }
}
