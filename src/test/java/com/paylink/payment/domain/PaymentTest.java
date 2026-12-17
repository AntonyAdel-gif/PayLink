package com.paylink.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

/** The payment life cycle of brief section 2.5 (US-11): only the drawn transitions are allowed. */
class PaymentTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    private static Payment newPayment() {
        PaymentOrder order = new PaymentOrder("PL-1001", "K1", UUID.randomUUID(), UUID.randomUUID(), false,
                UUID.randomUUID(), "ELECTROCO", "12345678", Map.of("meterNumber", "12345678"), Money.egp("350.00"),
                Money.egp("2.50"));
        return Payment.initiate(UUID.randomUUID(), order, NOW);
    }

    private static Payment sentToBiller() {
        Payment payment = newPayment();
        payment.holdFunds(UUID.randomUUID(), NOW);
        payment.sendToBiller(NOW);
        return payment;
    }

    private static void assertRefused(Runnable transition) {
        assertThatThrownBy(transition::run).isInstanceOfSatisfying(DomainException.class,
                e -> assertThat(e.getCode()).isEqualTo(Payment.ILLEGAL_TRANSITION));
    }

    @Test
    void newPaymentIsInitiatedWithTotalOfAmountAndFee() {
        Payment payment = newPayment();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.INITIATED);
        assertThat(payment.getOrder().total()).isEqualTo(Money.egp("352.50"));
        assertThat(payment.getHistory()).singleElement().satisfies(h -> assertThat(h.from()).isNull());
    }

    @Test
    void completedPaymentCannotBecomeFailed() {
        Payment payment = sentToBiller();
        payment.confirm("ELC-1", "confirmed", NOW);

        assertRefused(() -> payment.refuse("late refusal", NOW));
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
    }

    @Test
    void unknownPaymentCannotBeRefundedDirectly() {
        Payment payment = sentToBiller();
        payment.timeout(NOW, NOW.plusSeconds(60));

        assertRefused(() -> payment.refund(NOW));
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.UNKNOWN);
    }

    @Test
    void onlyFailedBecomesRefunded() {
        Payment payment = sentToBiller();
        payment.refuse("refused", NOW);
        payment.refund(NOW);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment.getStatus().isFinal()).isTrue();
    }

    @Test
    void initiatedPaymentCannotGoStraightToTheBiller() {
        Payment payment = newPayment();

        assertRefused(() -> payment.sendToBiller(NOW));
    }

    @Test
    void rejectedPaymentIsFinal() {
        Payment payment = newPayment();
        payment.reject("insufficient funds", NOW);

        assertRefused(() -> payment.holdFunds(UUID.randomUUID(), NOW));
        assertThat(payment.getStatusReason()).isEqualTo("insufficient funds");
    }

    @Test
    void rejectionNeedsAReason() {
        Payment payment = newPayment();

        assertThatThrownBy(() -> payment.reject(" ", NOW)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void everyTransitionIsRecordedInOrder() {
        Payment payment = sentToBiller();
        payment.timeout(NOW, NOW.plusSeconds(60));
        payment.confirm(null, "confirmed by re-query", NOW);

        assertThat(payment.getHistory()).extracting(StatusChange::to).containsExactly(PaymentStatus.INITIATED,
                PaymentStatus.FUNDS_HELD, PaymentStatus.SENT_TO_BILLER, PaymentStatus.UNKNOWN,
                PaymentStatus.COMPLETED);
        assertThat(payment.getNextRequeryAt()).isNull();
    }

    @Test
    void zeroAmountIsRefused() {
        assertThatThrownBy(() -> new PaymentOrder("PL-1", "K1", UUID.randomUUID(), UUID.randomUUID(), false,
                UUID.randomUUID(), "ELECTROCO", "1", Map.of(), Money.ZERO, Money.ZERO))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void requeryWithoutAnswerOnlyAppliesToUnknown() {
        Payment payment = sentToBiller();

        assertRefused(() -> payment.recordRequeryWithoutAnswer(null, NOW));
    }
}
