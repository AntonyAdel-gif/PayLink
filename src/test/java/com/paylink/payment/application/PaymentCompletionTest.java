package com.paylink.payment.application;

import static com.paylink.payment.application.PaymentFixture.CUSTOMER;
import static com.paylink.payment.application.PaymentFixture.CUSTOMER_WALLET;
import static com.paylink.payment.application.PaymentFixture.ELECTRICITY;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;
import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.in.dto.BillerCallbackCommand;
import com.paylink.payment.port.in.dto.CallbackOutcome;
import com.paylink.payment.port.in.dto.CallbackResult;
import com.paylink.payment.port.in.dto.PayBillCommand;
import com.paylink.payment.port.out.biller.BillerResult;

/** Answers that arrive after the payment call: callbacks (US-14), re-queries (US-13) and settlement (US-27). */
class PaymentCompletionTest {

    private final PaymentFixture f = new PaymentFixture();

    private String payWithAnswer(BillerResult answer) {
        f.biller.payAnswer = answer;
        return f.paymentService.pay(new PayBillCommand(CUSTOMER, ELECTRICITY, Map.of("meterNumber", "12345678"),
                Money.egp("350.00")), "K1").reference();
    }

    private BillerCallbackCommand callback(String id, String reference, CallbackOutcome outcome) {
        return new BillerCallbackCommand("ELECTROCO", id, reference, outcome, "ELC-9", null,
                outcome == CallbackOutcome.FAILED ? "number not active" : null);
    }

    private Payment payment(String reference) {
        return f.payments.findByReference(reference).orElseThrow();
    }

    @Test
    void acceptedPaymentWaitsForTheCallback() {
        String reference = payWithAnswer(BillerResult.accepted("TUN-1"));

        assertThat(payment(reference).getStatus()).isEqualTo(PaymentStatus.SENT_TO_BILLER);
        assertThat(payment(reference).getBillerReference()).isEqualTo("TUN-1");
    }

    @Test
    void successCallbackCompletesThePayment() {
        String reference = payWithAnswer(BillerResult.accepted("TUN-1"));

        CallbackResult result = f.completion.handle(callback("CB-1", reference, CallbackOutcome.SUCCESS));

        assertThat(result).isEqualTo(CallbackResult.PROCESSED);
        assertThat(payment(reference).getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(f.wallet.captures).hasSize(1);
    }

    @Test
    void duplicateCallbackIsIgnoredAndChargesOnce() {
        String reference = payWithAnswer(BillerResult.accepted("TUN-1"));
        f.completion.handle(callback("CB-1", reference, CallbackOutcome.SUCCESS));

        CallbackResult sameId = f.completion.handle(callback("CB-1", reference, CallbackOutcome.SUCCESS));
        CallbackResult newId = f.completion.handle(callback("CB-2", reference, CallbackOutcome.SUCCESS));

        assertThat(sameId).isEqualTo(CallbackResult.DUPLICATE_IGNORED);
        assertThat(newId).isEqualTo(CallbackResult.DUPLICATE_IGNORED);
        assertThat(f.wallet.captures).hasSize(1);
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("647.50"));
    }

    @Test
    void failedCallbackRefundsThePayment() {
        String reference = payWithAnswer(BillerResult.accepted("TUN-1"));

        f.completion.handle(callback("CB-1", reference, CallbackOutcome.FAILED));

        assertThat(payment(reference).getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("1000.00"));
    }

    @Test
    void callbackForAnUnknownReferenceIsReported() {
        CallbackResult result = f.completion.handle(callback("CB-1", "PL-NOPE", CallbackOutcome.SUCCESS));

        assertThat(result).isEqualTo(CallbackResult.UNKNOWN_PAYMENT);
    }

    @Test
    void callbackCanCompleteAnUnknownPayment() {
        String reference = payWithAnswer(BillerResult.timeout());

        f.completion.handle(callback("CB-1", reference, CallbackOutcome.SUCCESS));

        assertThat(payment(reference).getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(payment(reference).getNextRequeryAt()).isNull();
    }

    @Test
    void requeryBeforeOneMinuteDoesNothing() {
        payWithAnswer(BillerResult.timeout());
        f.clock.advance(Duration.ofSeconds(59));

        assertThat(f.requery.requeryDuePayments()).isZero();
        assertThat(f.biller.queried).isEmpty();
    }

    @Test
    void confirmationAtTheFiveMinuteRequeryCompletesThePayment() {
        String reference = payWithAnswer(BillerResult.timeout());

        f.clock.advance(Duration.ofMinutes(1));
        f.requery.requeryDuePayments();
        assertThat(payment(reference).getNextRequeryAt())
                .isEqualTo(PaymentFixture.START.plus(Duration.ofMinutes(5)));

        f.clock.advance(Duration.ofMinutes(4));
        f.biller.statusAnswer = BillerResult.paid("ELC-7");
        f.requery.requeryDuePayments();

        assertThat(f.biller.queried).hasSize(2);
        assertThat(payment(reference).getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(f.wallet.captures).hasSize(1);
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("647.50"));
    }

    @Test
    void refusalAtARequeryFailsAndRefunds() {
        String reference = payWithAnswer(BillerResult.timeout());
        f.biller.statusAnswer = BillerResult.refused("NOT_FOUND", "payment not found at the biller");
        f.clock.advance(Duration.ofMinutes(1));

        f.requery.requeryDuePayments();

        assertThat(payment(reference).getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("1000.00"));
    }

    @Test
    void afterThreeRequeriesWithoutAnswerThePaymentWaitsForReconciliation() {
        String reference = payWithAnswer(BillerResult.timeout());

        f.clock.advance(Duration.ofMinutes(1));
        f.requery.requeryDuePayments();
        f.clock.advance(Duration.ofMinutes(4));
        f.requery.requeryDuePayments();
        f.clock.advance(Duration.ofMinutes(10));
        f.requery.requeryDuePayments();
        f.clock.advance(Duration.ofHours(1));
        f.requery.requeryDuePayments();

        Payment unknown = payment(reference);
        assertThat(f.biller.queried).hasSize(3);
        assertThat(unknown.getStatus()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(unknown.getRequeryAttempts()).isEqualTo(3);
        assertThat(unknown.getNextRequeryAt()).isNull();
        assertThat(f.wallet.releases).isEmpty();
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("647.50"));
    }

    @Test
    void settlementFileCompletesAnUnknownPayment() {
        String reference = payWithAnswer(BillerResult.timeout());

        boolean changed = f.completion.confirm(SettlementMatchedEvent.of(f.clock.instant(), reference, "ELECTROCO",
                "ELC-5", LocalDate.of(2026, 12, 3)));

        assertThat(changed).isTrue();
        assertThat(payment(reference).getStatus()).isEqualTo(PaymentStatus.COMPLETED);
    }

    @Test
    void settlementFileDoesNotChangeAFinishedPayment() {
        String reference = payWithAnswer(BillerResult.refused("E1", "refused"));

        boolean changed = f.completion.confirm(SettlementMatchedEvent.of(f.clock.instant(), reference, "ELECTROCO",
                "ELC-5", LocalDate.of(2026, 12, 3)));

        assertThat(changed).isFalse();
        assertThat(payment(reference).getStatus()).isEqualTo(PaymentStatus.REFUNDED);
    }
}
