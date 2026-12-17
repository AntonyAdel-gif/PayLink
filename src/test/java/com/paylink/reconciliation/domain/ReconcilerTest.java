package com.paylink.reconciliation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;

/** The settlement comparison rules (FR-26). Hard case 7 is the Failed / Refunded one. */
class ReconcilerTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);

    @Test
    void aCompletedPaymentListedWithTheSameAmountMatches() {
        ReconciliationResult result = Reconciler.reconcile(file(line(2, "PL-1", "350.00")),
                List.of(payment("PL-1", "350.00", OutcomeStatus.COMPLETED)));

        assertThat(result.matched()).isEqualTo(1);
        assertThat(result.differences()).isEmpty();
        assertThat(result.toConfirm()).isEmpty();
    }

    @Test
    void hardCase7APaymentPayLinkHasAsFailedIsFlaggedAndNotChanged() {
        ReconciliationResult result = Reconciler.reconcile(file(line(2, "PL-1", "350.00"), line(3, "PL-2", "80.00")),
                List.of(payment("PL-1", "350.00", OutcomeStatus.FAILED),
                        payment("PL-2", "80.00", OutcomeStatus.REFUNDED)));

        assertThat(result.matched()).isZero();
        assertThat(result.toConfirm()).isEmpty();
        assertThat(result.differences()).extracting(ReconciliationDifference::paymentReference,
                ReconciliationDifference::type).containsExactly(
                        tuple("PL-1", DifferenceType.STATUS_MISMATCH),
                        tuple("PL-2", DifferenceType.STATUS_MISMATCH));
        assertThat(result.differences().getFirst().description())
                .isEqualTo("PayLink has FAILED but the biller lists it as paid");
    }

    @Test
    void anUnknownPaymentListedAsPaidMatchesAndIsConfirmed() {
        SettlementRecord paid = line(2, "PL-1", "350.00");

        ReconciliationResult result = Reconciler.reconcile(file(paid),
                List.of(payment("PL-1", "350.00", OutcomeStatus.UNKNOWN)));

        assertThat(result.matched()).isEqualTo(1);
        assertThat(result.differences()).isEmpty();
        assertThat(result.toConfirm()).containsExactly(paid);
    }

    @Test
    void anUnknownPaymentWithADifferentAmountIsFlaggedAndNotConfirmed() {
        ReconciliationResult result = Reconciler.reconcile(file(line(2, "PL-1", "300.00")),
                List.of(payment("PL-1", "350.00", OutcomeStatus.UNKNOWN)));

        assertThat(result.toConfirm()).isEmpty();
        assertThat(result.differences()).singleElement().satisfies(d -> {
            assertThat(d.type()).isEqualTo(DifferenceType.AMOUNT_MISMATCH);
            assertThat(d.description()).isEqualTo("PayLink has 350.00 EGP (UNKNOWN), the biller lists 300.00 EGP");
        });
    }

    @Test
    void aLineForAPaymentPayLinkDoesNotHaveIsMissingInPayLink() {
        ReconciliationResult result = Reconciler.reconcile(file(line(2, "PL-404", "50.00")), List.of());

        assertThat(result.differences()).extracting(ReconciliationDifference::type)
                .containsExactly(DifferenceType.MISSING_IN_PAYLINK);
    }

    @Test
    void aPaymentOfAnotherBillerIsNotUsedForThisFile() {
        PaymentOutcome aquaco = new PaymentOutcome("PL-1", "AQUACO", Money.egp("350.00"), OutcomeStatus.COMPLETED,
                DAY);

        ReconciliationResult result = Reconciler.reconcile(file(line(2, "PL-1", "350.00")), List.of(aquaco));

        assertThat(result.differences()).extracting(ReconciliationDifference::type)
                .containsExactly(DifferenceType.MISSING_IN_PAYLINK);
    }

    @Test
    void completedAndUnknownPaymentsOfTheDayThatTheFileDoesNotListAreMissingInFile() {
        ReconciliationResult result = Reconciler.reconcile(file(),
                List.of(payment("PL-1", "350.00", OutcomeStatus.COMPLETED),
                        payment("PL-2", "100.00", OutcomeStatus.UNKNOWN),
                        payment("PL-3", "100.00", OutcomeStatus.REFUNDED)));

        assertThat(result.differences()).extracting(ReconciliationDifference::paymentReference,
                ReconciliationDifference::type).containsExactly(
                        tuple("PL-1", DifferenceType.MISSING_IN_FILE),
                        tuple("PL-2", DifferenceType.MISSING_IN_FILE));
        assertThat(result.toConfirm()).isEmpty();
    }

    @Test
    void aPaymentOfAnotherDayIsNotExpectedInThisFile() {
        PaymentOutcome yesterday = new PaymentOutcome("PL-1", "ELECTROCO", Money.egp("350.00"),
                OutcomeStatus.COMPLETED, DAY.minusDays(1));

        ReconciliationResult result = Reconciler.reconcile(file(), List.of(yesterday));

        assertThat(result.differences()).isEmpty();
    }

    @Test
    void aPaymentFromLateLastNightSettledTodayStillMatches() {
        PaymentOutcome yesterday = new PaymentOutcome("PL-1", "ELECTROCO", Money.egp("350.00"),
                OutcomeStatus.COMPLETED, DAY.minusDays(1));

        ReconciliationResult result = Reconciler.reconcile(file(line(2, "PL-1", "350.00")), List.of(yesterday));

        assertThat(result.matched()).isEqualTo(1);
        assertThat(result.differences()).isEmpty();
    }

    @Test
    void aPaymentListedTwiceIsFlaggedOnce() {
        ReconciliationResult result = Reconciler.reconcile(file(line(2, "PL-1", "350.00"),
                line(3, "PL-1", "350.00")), List.of(payment("PL-1", "350.00", OutcomeStatus.COMPLETED)));

        assertThat(result.matched()).isEqualTo(1);
        assertThat(result.differences()).singleElement().satisfies(d -> {
            assertThat(d.type()).isEqualTo(DifferenceType.DUPLICATE_IN_FILE);
            assertThat(d.description()).isEqualTo("Listed again on line 3");
        });
    }

    private static SettlementFile file(SettlementRecord... records) {
        return new SettlementFile("ELECTROCO", DAY, "electroco-2026-12-15.csv", List.of(records));
    }

    private static SettlementRecord line(int number, String reference, String amount) {
        return new SettlementRecord(number, reference, "ELC-" + number, "12345678", Money.egp(amount));
    }

    private static PaymentOutcome payment(String reference, String amount, OutcomeStatus status) {
        return new PaymentOutcome(reference, "ELECTROCO", Money.egp(amount), status, DAY);
    }
}
