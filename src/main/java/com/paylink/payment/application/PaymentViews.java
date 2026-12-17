package com.paylink.payment.application;

import java.util.List;

import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentOrder;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.domain.StatusChange;
import com.paylink.payment.port.in.dto.PaymentDetailsView;
import com.paylink.payment.port.in.dto.PaymentHistoryView;
import com.paylink.payment.port.in.dto.PaymentResult;

/** Turns a payment into the records of the public API. */
final class PaymentViews {

    static final String BEING_PROCESSED = "Your payment is being processed";

    private PaymentViews() {
    }

    static PaymentResult result(Payment payment, boolean replayed) {
        PaymentOrder order = payment.getOrder();
        return new PaymentResult(payment.getReference(), payment.getStatus().name(), order.amount(), order.fee(),
                order.total(), message(payment), replayed);
    }

    /** What the customer is told (US-13: "being processed" while the answer is not known). */
    static String message(Payment payment) {
        return switch (payment.getStatus()) {
            case COMPLETED -> "Payment completed";
            case REJECTED -> payment.getStatusReason();
            case FAILED, REFUNDED -> "Payment failed: " + failureReason(payment)
                    + (payment.getStatus() == PaymentStatus.REFUNDED
                            ? ". The held money was returned to your wallet" : "");
            case INITIATED, FUNDS_HELD, SENT_TO_BILLER, UNKNOWN -> BEING_PROCESSED;
        };
    }

    static PaymentDetailsView details(Payment payment) {
        PaymentOrder order = payment.getOrder();
        List<PaymentHistoryView> history = payment.getHistory().stream().map(PaymentViews::history).toList();
        return new PaymentDetailsView(payment.getReference(), payment.getStatus().name(), order.payerUserId(),
                order.serviceId(), order.billerCode(), order.accountRef(), order.amount(), order.fee(), order.total(),
                payment.getCreatedAt(), payment.getUpdatedAt(), history);
    }

    private static PaymentHistoryView history(StatusChange change) {
        return new PaymentHistoryView(change.from() == null ? null : change.from().name(), change.to().name(),
                change.reason(), change.occurredAt());
    }

    /** The biller's refusal reason, kept on the Failed entry even after the payment became Refunded. */
    private static String failureReason(Payment payment) {
        List<StatusChange> history = payment.getHistory();
        for (int i = history.size() - 1; i >= 0; i--) {
            if (history.get(i).to() == PaymentStatus.FAILED) {
                return history.get(i).reason();
            }
        }
        return payment.getStatusReason();
    }
}
