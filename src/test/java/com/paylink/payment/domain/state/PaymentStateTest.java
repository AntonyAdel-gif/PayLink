package com.paylink.payment.domain.state;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.paylink.common.domain.DomainException;
import com.paylink.payment.domain.PaymentStatus;

/**
 * The State pattern classes of the payment life cycle (brief section 2.5, FR-11): each state allows only the
 * moves drawn in the diagram and refuses every other one.
 */
class PaymentStateTest {

    /** Every action a payment can be asked to take, and how to ask a state for it. */
    private enum Action {
        HOLD_FUNDS(PaymentState::holdFunds),
        REJECT(PaymentState::reject),
        SEND_TO_BILLER(PaymentState::sendToBiller),
        CONFIRM(PaymentState::confirm),
        REFUSE(PaymentState::refuse),
        TIMEOUT(PaymentState::timeout),
        REFUND(PaymentState::refund),
        REQUERY(PaymentState::requery);

        private final UnaryOperator<PaymentState> call;

        Action(UnaryOperator<PaymentState> call) {
            this.call = call;
        }
    }

    /** The diagram of brief section 2.5: from each state, the actions allowed and where they lead. */
    private static final Map<PaymentStatus, Map<Action, PaymentStatus>> DRAWN = new EnumMap<>(PaymentStatus.class);

    static {
        for (PaymentStatus status : PaymentStatus.values()) {
            DRAWN.put(status, new EnumMap<>(Action.class));
        }
        DRAWN.get(PaymentStatus.INITIATED).put(Action.HOLD_FUNDS, PaymentStatus.FUNDS_HELD);
        DRAWN.get(PaymentStatus.INITIATED).put(Action.REJECT, PaymentStatus.REJECTED);
        DRAWN.get(PaymentStatus.FUNDS_HELD).put(Action.SEND_TO_BILLER, PaymentStatus.SENT_TO_BILLER);
        DRAWN.get(PaymentStatus.SENT_TO_BILLER).put(Action.CONFIRM, PaymentStatus.COMPLETED);
        DRAWN.get(PaymentStatus.SENT_TO_BILLER).put(Action.REFUSE, PaymentStatus.FAILED);
        DRAWN.get(PaymentStatus.SENT_TO_BILLER).put(Action.TIMEOUT, PaymentStatus.UNKNOWN);
        DRAWN.get(PaymentStatus.UNKNOWN).put(Action.CONFIRM, PaymentStatus.COMPLETED);
        DRAWN.get(PaymentStatus.UNKNOWN).put(Action.REFUSE, PaymentStatus.FAILED);
        DRAWN.get(PaymentStatus.UNKNOWN).put(Action.REQUERY, PaymentStatus.UNKNOWN);
        DRAWN.get(PaymentStatus.FAILED).put(Action.REFUND, PaymentStatus.REFUNDED);
    }

    @ParameterizedTest
    @EnumSource(PaymentStatus.class)
    void eachStatusHasItsOwnStateObject(PaymentStatus status) {
        assertThat(PaymentState.of(status).status()).isEqualTo(status);
    }

    @ParameterizedTest
    @EnumSource(PaymentStatus.class)
    void aStateAllowsOnlyTheDrawnMoves(PaymentStatus status) {
        PaymentState state = PaymentState.of(status);
        for (Action action : Action.values()) {
            PaymentStatus target = DRAWN.get(status).get(action);
            if (target != null) {
                assertThat(action.call.apply(state).status()).as("%s -> %s", status, action).isEqualTo(target);
            } else {
                assertThatThrownBy(() -> action.call.apply(state)).as("%s -> %s", status, action)
                        .isInstanceOfSatisfying(DomainException.class,
                                e -> assertThat(e.getCode()).isEqualTo(PaymentState.ILLEGAL_TRANSITION));
            }
        }
    }

    @Test
    void completedRejectedAndRefundedAreFinal() {
        assertThat(PaymentState.of(PaymentStatus.COMPLETED).isFinal()).isTrue();
        assertThat(PaymentState.of(PaymentStatus.REJECTED).isFinal()).isTrue();
        assertThat(PaymentState.of(PaymentStatus.REFUNDED).isFinal()).isTrue();
    }

    @Test
    void theOtherStatesAreNotFinal() {
        assertThat(PaymentState.of(PaymentStatus.INITIATED).isFinal()).isFalse();
        assertThat(PaymentState.of(PaymentStatus.FUNDS_HELD).isFinal()).isFalse();
        assertThat(PaymentState.of(PaymentStatus.SENT_TO_BILLER).isFinal()).isFalse();
        assertThat(PaymentState.of(PaymentStatus.UNKNOWN).isFinal()).isFalse();
        assertThat(PaymentState.of(PaymentStatus.FAILED).isFinal()).isFalse();
    }

    @Test
    void anUnknownPaymentIsNeverRefundedDirectly() {
        // Hard case 2: the money stays held until the biller or reconciliation answers
        assertThatThrownBy(() -> PaymentState.of(PaymentStatus.UNKNOWN).refund())
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("UNKNOWN");
    }
}
