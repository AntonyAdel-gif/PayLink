package com.paylink.payment.domain.state;

import com.paylink.common.domain.DomainException;
import com.paylink.payment.domain.PaymentStatus;

/**
 * One state of a payment (State pattern). Each action returns the state the payment moves to. By default an
 * action is refused; a state class overrides only the actions drawn for it in brief section 2.5.
 */
public interface PaymentState {

    String ILLEGAL_TRANSITION = "PAYMENT_ILLEGAL_TRANSITION";

    /** The value saved in the database for this state. */
    PaymentStatus status();

    /** Completed, Rejected and Refunded never change again. */
    default boolean isFinal() {
        return false;
    }

    /** The wallet hold was placed. */
    default PaymentState holdFunds() {
        throw refused("hold funds for");
    }

    /** A limit or fraud rule failed, or the wallet has too little money. */
    default PaymentState reject() {
        throw refused("reject");
    }

    default PaymentState sendToBiller() {
        throw refused("send to the biller");
    }

    /** The biller confirmed the payment. */
    default PaymentState confirm() {
        throw refused("confirm");
    }

    /** The biller refused the payment. */
    default PaymentState refuse() {
        throw refused("refuse");
    }

    /** The biller did not answer in time. */
    default PaymentState timeout() {
        throw refused("time out");
    }

    /** The held money was returned to the wallet. */
    default PaymentState refund() {
        throw refused("refund");
    }

    /** A re-query gave no final answer; the payment stays where it is. */
    default PaymentState requery() {
        throw refused("re-query");
    }

    private DomainException refused(String action) {
        return new DomainException(ILLEGAL_TRANSITION, "cannot " + action + " a payment that is " + status());
    }

    /** The state object for a saved status. */
    static PaymentState of(PaymentStatus status) {
        return switch (status) {
            case INITIATED -> InitiatedState.INSTANCE;
            case FUNDS_HELD -> FundsHeldState.INSTANCE;
            case SENT_TO_BILLER -> SentToBillerState.INSTANCE;
            case COMPLETED -> CompletedState.INSTANCE;
            case FAILED -> FailedState.INSTANCE;
            case UNKNOWN -> UnknownState.INSTANCE;
            case REJECTED -> RejectedState.INSTANCE;
            case REFUNDED -> RefundedState.INSTANCE;
        };
    }
}
