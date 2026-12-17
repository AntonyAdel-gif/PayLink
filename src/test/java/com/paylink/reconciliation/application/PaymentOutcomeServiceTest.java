package com.paylink.reconciliation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;
import com.paylink.common.events.PaymentCompletedEvent;
import com.paylink.common.events.PaymentFailedEvent;
import com.paylink.common.events.PaymentRefundedEvent;
import com.paylink.common.events.PaymentRejectedEvent;
import com.paylink.common.events.PaymentUnknownEvent;
import com.paylink.reconciliation.domain.OutcomeStatus;
import com.paylink.reconciliation.domain.PaymentOutcome;
import com.paylink.reconciliation.port.out.ReconciliationSettings;

class PaymentOutcomeServiceTest {

    /** 23:30 UTC on 14 December is already 15 December in Cairo (UTC+2). */
    private static final Instant LATE_EVENING_UTC = Instant.parse("2026-12-14T23:30:00Z");
    private static final UUID PAYER = UUID.randomUUID();

    private final InMemoryReconciliationStore store = new InMemoryReconciliationStore();
    private final PaymentOutcomeService service = new PaymentOutcomeService(store, store, new ReconciliationSettings() {
        @Override
        public ZoneId zone() {
            return ZoneId.of("Africa/Cairo");
        }

        @Override
        public List<String> billers() {
            return List.of("ELECTROCO");
        }
    }, Clock.fixed(LATE_EVENING_UTC, ZoneOffset.UTC));

    @Test
    void aCompletedPaymentIsRecordedOnTheLocalDayOfTheEvent() {
        service.record(completed("PL-1"));

        assertThat(store.outcomes.get("PL-1")).isEqualTo(new PaymentOutcome("PL-1", "ELECTROCO",
                Money.egp("350.00"), OutcomeStatus.COMPLETED, LocalDate.of(2026, 12, 15)));
    }

    @Test
    void anUnknownPaymentLaterCompletedKeepsItsFirstDay() {
        service.record(PaymentUnknownEvent.of(LATE_EVENING_UTC, "PL-1", PAYER, "ELECTROCO", Money.egp("350.00")));
        service.record(PaymentCompletedEvent.of(LATE_EVENING_UTC.plusSeconds(86_400), "PL-1", PAYER, "ELECTROCO",
                Money.egp("350.00"), Money.egp("2.50"), false));

        PaymentOutcome outcome = store.outcomes.get("PL-1");
        assertThat(outcome.status()).isEqualTo(OutcomeStatus.COMPLETED);
        assertThat(outcome.paymentDate()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    void aFailedPaymentBecomesRefundedEvenIfTheEventsArriveTheOtherWayRound() {
        service.record(PaymentRefundedEvent.of(LATE_EVENING_UTC, "PL-1", PAYER, "ELECTROCO", Money.egp("350.00"),
                Money.egp("352.50")));
        service.record(PaymentFailedEvent.of(LATE_EVENING_UTC, "PL-1", PAYER, "ELECTROCO", Money.egp("350.00"),
                "Invalid meter (E-12)"));

        assertThat(store.outcomes.get("PL-1").status()).isEqualTo(OutcomeStatus.REFUNDED);
        assertThat(store.saves).isEqualTo(1);
    }

    @Test
    void theSameEventDeliveredTwiceIsRecordedOnce() {
        PaymentCompletedEvent event = completed("PL-1");

        service.record(event);
        service.record(event);

        assertThat(store.saves).isEqualTo(1);
    }

    @Test
    void aRejectedPaymentNeverReachedABillerAndIsNotKept() {
        service.record(PaymentRejectedEvent.of(LATE_EVENING_UTC, "PL-1", PAYER, "ELECTROCO", Money.egp("350.00"),
                "Insufficient funds"));

        assertThat(store.outcomes).isEmpty();
        assertThat(store.processed).isEmpty();
    }

    private static PaymentCompletedEvent completed(String reference) {
        return PaymentCompletedEvent.of(LATE_EVENING_UTC, reference, PAYER, "ELECTROCO", Money.egp("350.00"),
                Money.egp("2.50"), false);
    }
}
