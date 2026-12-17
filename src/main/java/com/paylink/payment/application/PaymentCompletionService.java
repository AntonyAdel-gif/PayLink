package com.paylink.payment.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.fees.port.in.CalculateCommissionUseCase;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentOrder;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.in.ConfirmFromSettlementUseCase;
import com.paylink.payment.port.in.HandleBillerCallbackUseCase;
import com.paylink.payment.port.in.dto.BillerCallbackCommand;
import com.paylink.payment.port.in.dto.CallbackOutcome;
import com.paylink.payment.port.in.dto.CallbackResult;
import com.paylink.payment.port.out.BillerCallbackLog;
import com.paylink.payment.port.out.PaymentEventPublisher;
import com.paylink.payment.port.out.PaymentRepository;
import com.paylink.payment.port.out.PaymentTimings;
import com.paylink.payment.port.out.biller.BillerResult;
import com.paylink.wallet.port.in.CaptureHoldUseCase;
import com.paylink.wallet.port.in.PayCommissionUseCase;
import com.paylink.wallet.port.in.ReleaseHoldUseCase;
import com.paylink.wallet.port.in.dto.CaptureHoldCommand;
import com.paylink.wallet.port.in.dto.PayCommissionCommand;
import com.paylink.wallet.port.in.dto.ReleaseHoldCommand;

/**
 * TX-2 of a payment: apply the biller's answer, wherever it comes from (the payment call, a callback, a
 * re-query or the settlement file). Each answer locks the payment row first, so two answers arriving
 * together cannot both apply (hard case 6).
 *
 * <ul>
 *   <li>Paid: capture the hold, credit the fee, pay the agent commission, then Completed.</li>
 *   <li>Refused: Failed, release the hold, then Refunded (hard case 3).</li>
 *   <li>No answer: Unknown; the money stays held and the payment is re-queried (hard case 2).</li>
 * </ul>
 * Money moves are done by the wallet in this same transaction, with an audit record each.
 */
@Service
public class PaymentCompletionService implements HandleBillerCallbackUseCase, ConfirmFromSettlementUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(PaymentCompletionService.class);

    private final PaymentRepository payments;
    private final BillerCallbackLog callbacks;
    private final CaptureHoldUseCase capture;
    private final ReleaseHoldUseCase release;
    private final PayCommissionUseCase commissions;
    private final CalculateCommissionUseCase commissionRule;
    private final PaymentEventPublisher events;
    private final PaymentTimings timings;
    private final Clock clock;

    public PaymentCompletionService(PaymentRepository payments, BillerCallbackLog callbacks,
            CaptureHoldUseCase capture, ReleaseHoldUseCase release, PayCommissionUseCase commissions,
            CalculateCommissionUseCase commissionRule, PaymentEventPublisher events, PaymentTimings timings,
            Clock clock) {
        this.payments = payments;
        this.callbacks = callbacks;
        this.capture = capture;
        this.release = release;
        this.commissions = commissions;
        this.commissionRule = commissionRule;
        this.events = events;
        this.timings = timings;
        this.clock = clock;
    }

    /** The answer to the payment call itself. Ignored if a callback already decided the payment. */
    @Transactional
    public Payment applyPaymentAnswer(String reference, BillerResult result) {
        Payment payment = lock(reference);
        if (payment.getStatus() != PaymentStatus.SENT_TO_BILLER) {
            LOG.info("Payment {} is already {}; the payment answer {} is ignored", reference, payment.getStatus(),
                    result.outcome());
            return payment;
        }
        Instant now = clock.instant();
        switch (result.outcome()) {
            case PAID -> complete(payment, result.billerReference(), "confirmed by " + billerOf(payment), now);
            case REFUSED -> failAndRefund(payment, refusalReason(result), now);
            case ACCEPTED -> payment.recordBillerReference(result.billerReference(), now);
            default -> markUnknown(payment, now);
        }
        payments.save(payment);
        return payment;
    }

    /** A re-query of an Unknown payment (after 1, 5 and 15 minutes). */
    @Transactional
    public void applyRequeryAnswer(String reference, BillerResult result) {
        Payment payment = lock(reference);
        if (payment.getStatus() != PaymentStatus.UNKNOWN) {
            return;
        }
        Instant now = clock.instant();
        switch (result.outcome()) {
            case PAID -> complete(payment, result.billerReference(), "confirmed by re-query", now);
            case REFUSED -> failAndRefund(payment, refusalReason(result), now);
            default -> payment.recordRequeryWithoutAnswer(nextRequeryAfter(payment), now);
        }
        payments.save(payment);
    }

    /** FR-14: a biller callback. Duplicates and answers for finished payments are ignored and logged. */
    @Override
    @Transactional
    public CallbackResult handle(BillerCallbackCommand command) {
        if (command.callbackId() == null || command.callbackId().isBlank()) {
            throw new IllegalArgumentException("callbackId must not be blank");
        }
        Optional<Payment> found = payments.findByReferenceForUpdate(command.paymentReference())
                .filter(p -> p.getOrder().billerCode().equalsIgnoreCase(command.billerCode()));
        if (found.isEmpty()) {
            LOG.warn("Callback {} from {} names unknown payment {}", command.callbackId(), command.billerCode(),
                    command.paymentReference());
            return CallbackResult.UNKNOWN_PAYMENT;
        }
        Instant now = clock.instant();
        if (!callbacks.recordIfNew(command.billerCode(), command.callbackId(), command.paymentReference(), now)) {
            LOG.info("Duplicate callback {} for payment {} ignored", command.callbackId(),
                    command.paymentReference());
            return CallbackResult.DUPLICATE_IGNORED;
        }
        Payment payment = found.get();
        if (payment.getStatus() != PaymentStatus.SENT_TO_BILLER && payment.getStatus() != PaymentStatus.UNKNOWN) {
            LOG.info("Callback {} ignored: payment {} is already {}", command.callbackId(),
                    command.paymentReference(), payment.getStatus());
            return CallbackResult.DUPLICATE_IGNORED;
        }
        if (command.outcome() == CallbackOutcome.SUCCESS) {
            complete(payment, command.billerReference(), "confirmed by callback", now);
        } else {
            failAndRefund(payment, callbackReason(command), now);
        }
        payments.save(payment);
        return CallbackResult.PROCESSED;
    }

    /** The settlement file lists an Unknown payment as paid: the only automatic reconciliation transition. */
    @Override
    @Transactional
    public boolean confirm(SettlementMatchedEvent event) {
        Optional<Payment> found = payments.findByReferenceForUpdate(event.paymentReference());
        if (found.isEmpty() || found.get().getStatus() != PaymentStatus.UNKNOWN) {
            return false;
        }
        Payment payment = found.get();
        complete(payment, event.billerReference(), "confirmed by settlement file " + event.settlementDate(),
                clock.instant());
        payments.save(payment);
        return true;
    }

    private void complete(Payment payment, String billerReference, String reason, Instant now) {
        PaymentOrder order = payment.getOrder();
        capture.capture(new CaptureHoldCommand(payment.getHoldId(), order.reference(), order.fee(), null));
        if (order.agentPayment()) {
            Money commission = commissionRule.calculateCommission(order.fee());
            commissions.payCommission(new PayCommissionCommand(order.walletId(), order.reference(), commission,
                    null));
        }
        payment.confirm(billerReference, reason, now);
        events.publish(PaymentEvents.completed(payment, now));
    }

    private void failAndRefund(Payment payment, String reason, Instant now) {
        payment.refuse(reason, now);
        events.publish(PaymentEvents.failed(payment, now));
        release.release(new ReleaseHoldCommand(payment.getHoldId(), payment.getReference(), reason, null));
        payment.refund(now);
        events.publish(PaymentEvents.refunded(payment, now));
    }

    private void markUnknown(Payment payment, Instant now) {
        List<Duration> delays = timings.unknownRequeryDelays();
        payment.timeout(now, delays.isEmpty() ? null : now.plus(delays.getFirst()));
        events.publish(PaymentEvents.unknown(payment, now));
    }

    /** Re-query times count from the moment the payment became Unknown; null after the last one. */
    private Instant nextRequeryAfter(Payment payment) {
        List<Duration> delays = timings.unknownRequeryDelays();
        int next = payment.getRequeryAttempts() + 1;
        return next < delays.size() ? payment.getUnknownSince().plus(delays.get(next)) : null;
    }

    private Payment lock(String reference) {
        return payments.findByReferenceForUpdate(reference)
                .orElseThrow(() -> new NotFoundException("Payment", reference));
    }

    private static String billerOf(Payment payment) {
        return payment.getOrder().billerCode();
    }

    private static String refusalReason(BillerResult result) {
        String reason = result.message() != null && !result.message().isBlank() ? result.message()
                : "refused by the biller";
        return result.errorCode() == null ? reason : reason + " (" + result.errorCode() + ")";
    }

    private static String callbackReason(BillerCallbackCommand command) {
        String reason = command.message() != null && !command.message().isBlank() ? command.message()
                : "refused by the biller";
        return command.errorCode() == null ? reason : reason + " (" + command.errorCode() + ")";
    }
}
