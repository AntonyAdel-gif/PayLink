package com.paylink.payment.application;

import static com.paylink.payment.application.PaymentFixture.AGENT;
import static com.paylink.payment.application.PaymentFixture.AGENT_WALLET;
import static com.paylink.payment.application.PaymentFixture.CUSTOMER;
import static com.paylink.payment.application.PaymentFixture.CUSTOMER_WALLET;
import static com.paylink.payment.application.PaymentFixture.ELECTRICITY;
import static com.paylink.payment.application.PaymentFixture.ADMIN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.common.events.PaymentCompletedEvent;
import com.paylink.common.events.PaymentFailedEvent;
import com.paylink.common.events.PaymentRefundedEvent;
import com.paylink.common.events.PaymentRejectedEvent;
import com.paylink.common.events.PaymentUnknownEvent;
import com.paylink.fraud.port.in.dto.FraudDecision;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.in.dto.InquireBillCommand;
import com.paylink.payment.port.in.dto.PayBillCommand;
import com.paylink.payment.port.in.dto.PaymentDetailsView;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.in.dto.QuoteView;
import com.paylink.payment.port.out.biller.BillerResult;

/** Paying a bill end to end with fakes: brief section 2.5 and user stories US-8 to US-19 and US-22. */
class PaymentServiceTest {

    private final PaymentFixture f = new PaymentFixture();

    private PaymentResult pay(String amount, String key) {
        return f.paymentService.pay(command(CUSTOMER, amount), key);
    }

    private static PayBillCommand command(java.util.UUID payer, String amount) {
        return new PayBillCommand(payer, ELECTRICITY, Map.of("meterNumber", "12345678"), Money.egp(amount));
    }

    @Test
    void inquiryShowsAmountFeeAndTotalWithoutCreatingAPayment() {
        QuoteView quote = f.paymentService.inquire(new InquireBillCommand(ELECTRICITY,
                Map.of("meterNumber", "12345678")));

        assertThat(quote.amount()).isEqualTo(Money.egp("350.00"));
        assertThat(quote.fee()).isEqualTo(Money.egp("2.50"));
        assertThat(quote.total()).isEqualTo(Money.egp("352.50"));
        assertThat(quote.customerName()).isEqualTo("Sara Ahmed");
        assertThat(f.payments.byReference).isEmpty();
    }

    @Test
    void paidBillIsCompletedAndChargedBillPlusFee() {
        PaymentResult result = pay("350.00", "K1");

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.total()).isEqualTo(Money.egp("352.50"));
        assertThat(result.replayed()).isFalse();
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("647.50"));
        assertThat(f.wallet.captures).singleElement()
                .satisfies(c -> assertThat(c.fee()).isEqualTo(Money.egp("2.50")));
        assertThat(f.events(PaymentCompletedEvent.class)).hasSize(1);
        assertThat(f.biller.paid).singleElement()
                .satisfies(r -> assertThat(r.accountRef()).isEqualTo("12345678"));
        assertThat(f.payments.only().getHistory()).extracting(h -> h.to()).containsExactly(
                PaymentStatus.INITIATED, PaymentStatus.FUNDS_HELD, PaymentStatus.SENT_TO_BILLER,
                PaymentStatus.COMPLETED);
    }

    @Test
    void sameIdempotencyKeyReturnsTheFirstResultAndChargesOnce() {
        PaymentResult first = pay("350.00", "K1");
        PaymentResult second = pay("350.00", "K1");

        assertThat(second.replayed()).isTrue();
        assertThat(second.reference()).isEqualTo(first.reference());
        assertThat(f.wallet.holds).hasSize(1);
        assertThat(f.biller.paid).hasSize(1);
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("647.50"));
    }

    @Test
    void twoIdenticalRequestsAtTheSameMomentCreateOnePayment() {
        PaymentResult first = pay("350.00", "K1");
        f.payments.simulateConcurrentDuplicate = true;

        PaymentResult second = f.paymentService.pay(command(CUSTOMER, "350.00"), "K1");

        assertThat(second.replayed()).isTrue();
        assertThat(second.reference()).isEqualTo(first.reference());
        assertThat(f.wallet.holds).hasSize(1);
    }

    @Test
    void reusingAKeyForADifferentPaymentIsRefused() {
        pay("350.00", "K1");

        assertThatThrownBy(() -> pay("100.00", "K1"))
                .isInstanceOfSatisfying(DomainException.class,
                        e -> assertThat(e.getCode()).isEqualTo("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void missingIdempotencyKeyIsRefused() {
        assertThatThrownBy(() -> pay("350.00", " "))
                .isInstanceOfSatisfying(DomainException.class,
                        e -> assertThat(e.getCode()).isEqualTo("IDEMPOTENCY_KEY_REQUIRED"));
    }

    @Test
    void failedFraudCheckRejectsWithoutHoldingMoney() {
        f.fraudRule = r -> FraudDecision.reject("DAILY_LIMIT", "daily limit of 5,000.00 EGP exceeded");

        PaymentResult result = pay("350.00", "K1");

        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(result.message()).isEqualTo("daily limit of 5,000.00 EGP exceeded");
        assertThat(f.wallet.holds).isEmpty();
        assertThat(f.biller.paid).isEmpty();
        assertThat(f.events(PaymentRejectedEvent.class)).hasSize(1);
    }

    @Test
    void fraudCheckGetsTodaysTotalAndTheAttemptsInTheWindow() {
        pay("300.00", "K1");
        f.fraudRule = r -> FraudDecision.reject("DAILY_LIMIT", "limit");
        pay("200.00", "K2");
        f.clock.advance(Duration.ofSeconds(30));
        f.fraudRule = r -> FraudDecision.pass();

        pay("100.00", "K3");

        assertThat(f.fraudRequests.getLast().paidToday()).isEqualTo(Money.egp("300.00"));
        assertThat(f.fraudRequests.getLast().paymentsInWindow()).isEqualTo(2);
        f.clock.advance(Duration.ofSeconds(61));
        pay("100.00", "K4");
        assertThat(f.fraudRequests.getLast().paymentsInWindow()).isZero();
    }

    @Test
    void amountOutsideTheServiceLimitsIsRejectedBeforeTheFraudCheck() {
        PaymentResult result = pay("4.00", "K1");

        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(result.message()).isEqualTo("below the minimum of 5.00 EGP for Electricity");
        assertThat(f.fraudRequests).isEmpty();
    }

    @Test
    void notEnoughMoneyRejectsThePayment() {
        PaymentResult result = pay("999.00", "K1");

        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(result.message()).startsWith("Insufficient funds");
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("1000.00"));
    }

    @Test
    void secondPaymentIsRejectedWhenTheFirstHoldsTheMoney() {
        f.wallet.balances.put(CUSTOMER_WALLET, Money.egp("400.00"));
        f.biller.payAnswer = BillerResult.timeout();

        PaymentResult first = pay("350.00", "K1");
        PaymentResult second = pay("350.00", "K2");

        assertThat(first.status()).isEqualTo("UNKNOWN");
        assertThat(second.status()).isEqualTo("REJECTED");
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("47.50"));
    }

    @Test
    void refusedPaymentIsFailedThenRefundedWithAClearReason() {
        f.biller.payAnswer = BillerResult.refused("AMOUNT_ABOVE_BILL", "amount is above the bill");

        PaymentResult result = pay("350.00", "K1");

        assertThat(result.status()).isEqualTo("REFUNDED");
        assertThat(result.message()).contains("amount is above the bill");
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("1000.00"));
        assertThat(f.wallet.releases).hasSize(1);
        assertThat(f.wallet.captures).isEmpty();
        assertThat(f.events(PaymentFailedEvent.class)).hasSize(1);
        assertThat(f.events(PaymentRefundedEvent.class)).singleElement()
                .satisfies(e -> assertThat(e.refundedTotal()).isEqualTo(Money.egp("352.50")));
    }

    @Test
    void timeoutMakesThePaymentUnknownAndKeepsTheMoneyHeld() {
        f.biller.payAnswer = BillerResult.timeout();

        PaymentResult result = pay("350.00", "K1");

        assertThat(result.status()).isEqualTo("UNKNOWN");
        assertThat(result.message()).isEqualTo("Your payment is being processed");
        assertThat(f.available(CUSTOMER_WALLET)).isEqualTo(Money.egp("647.50"));
        assertThat(f.wallet.releases).isEmpty();
        assertThat(f.payments.only().getNextRequeryAt()).isEqualTo(PaymentFixture.START.plus(Duration.ofMinutes(1)));
        assertThat(f.events(PaymentUnknownEvent.class)).hasSize(1);
    }

    @Test
    void anAdapterThatThrowsIsTreatedAsNoAnswer() {
        f.biller.payAnswer = null;

        PaymentResult result = pay("350.00", "K1");

        assertThat(result.status()).isEqualTo("UNKNOWN");
        assertThat(f.wallet.releases).isEmpty();
    }

    @Test
    void agentPaymentChargesTheAgentAndPaysCommission() {
        PaymentResult result = f.paymentService.pay(command(AGENT, "350.00"), "K1");

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(f.wallet.commissions).singleElement().satisfies(c -> {
            assertThat(c.agentWalletId()).isEqualTo(AGENT_WALLET);
            assertThat(c.commission()).isEqualTo(Money.egp("1.00"));
        });
        assertThat(f.available(AGENT_WALLET)).isEqualTo(Money.egp("648.50"));
        assertThat(f.events(PaymentCompletedEvent.class).getFirst().agentPayment()).isTrue();
    }

    @Test
    void customerPaymentPaysNoCommission() {
        pay("350.00", "K1");

        assertThat(f.wallet.commissions).isEmpty();
    }

    @Test
    void onlyCustomersAndAgentsCanPay() {
        assertThatThrownBy(() -> f.paymentService.pay(command(ADMIN, "350.00"), "K1"))
                .isInstanceOfSatisfying(DomainException.class,
                        e -> assertThat(e.getCode()).isEqualTo("NOT_A_PAYER"));
    }

    @Test
    void disabledServiceAcceptsNoNewPayment() {
        f.service = PaymentFixture.electricity(false);

        assertThatThrownBy(() -> pay("350.00", "K1"))
                .isInstanceOfSatisfying(DomainException.class,
                        e -> assertThat(e.getCode()).isEqualTo("SERVICE_INACTIVE"));
        assertThat(f.payments.byReference).isEmpty();
    }

    @Test
    void missingRequiredFieldIsRefused() {
        PayBillCommand noMeter = new PayBillCommand(CUSTOMER, ELECTRICITY, Map.of(), Money.egp("350.00"));

        assertThatThrownBy(() -> f.paymentService.pay(noMeter, "K1"))
                .isInstanceOfSatisfying(DomainException.class,
                        e -> assertThat(e.getCode()).isEqualTo("MISSING_FIELD"));
    }

    @Test
    void supportSeesEveryStateChangeOfAPayment() {
        String reference = pay("350.00", "K1").reference();

        Optional<PaymentDetailsView> found = f.paymentService.findByReference(reference);

        assertThat(found).hasValueSatisfying(d -> {
            assertThat(d.status()).isEqualTo("COMPLETED");
            assertThat(d.history()).hasSize(4);
            assertThat(d.history().getFirst().fromStatus()).isNull();
        });
        assertThat(f.paymentService.findByReference("PL-NOPE")).isEmpty();
    }

    @Test
    void paymentHistoryAlwaysEndsInTheCurrentStatus() {
        f.biller.payAnswer = BillerResult.refused("E1", "refused");
        pay("350.00", "K1");

        Payment payment = f.payments.only();
        assertThat(payment.getHistory().getLast().to()).isEqualTo(payment.getStatus());
    }
}
