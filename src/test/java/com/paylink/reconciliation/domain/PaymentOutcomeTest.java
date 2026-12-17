package com.paylink.reconciliation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.paylink.common.domain.Money;

/** Events can arrive in any order; an outcome only moves forward. */
class PaymentOutcomeTest {

    @ParameterizedTest(name = "{0} then {1} -> {2}")
    @CsvSource({
        "UNKNOWN, COMPLETED, COMPLETED",
        "UNKNOWN, FAILED, FAILED",
        "FAILED, REFUNDED, REFUNDED",
        "UNKNOWN, REFUNDED, REFUNDED",
        "REFUNDED, FAILED, REFUNDED",
        "COMPLETED, UNKNOWN, COMPLETED",
        "REFUNDED, UNKNOWN, REFUNDED",
        "FAILED, UNKNOWN, FAILED",
        "COMPLETED, REFUNDED, COMPLETED",
        "COMPLETED, COMPLETED, COMPLETED"
    })
    void anOutcomeOnlyMovesForward(OutcomeStatus from, OutcomeStatus event, OutcomeStatus expected) {
        assertThat(outcome(from).advanceTo(event).status()).isEqualTo(expected);
    }

    @Test
    void anIgnoredEventReturnsTheSameOutcome() {
        PaymentOutcome completed = outcome(OutcomeStatus.COMPLETED);

        assertThat(completed.advanceTo(OutcomeStatus.UNKNOWN)).isSameAs(completed);
    }

    private static PaymentOutcome outcome(OutcomeStatus status) {
        return new PaymentOutcome("PL-1", "ELECTROCO", Money.egp("10.00"), status, LocalDate.of(2026, 12, 15));
    }
}
