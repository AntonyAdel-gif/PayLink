package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.out.biller.BillerResult;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * Hard case 4 (FR-5, FR-9, US-19): payments from one wallet arrive at the same moment. The wallet row is locked
 * while the balance is checked and the hold is placed, so the money can be spent only once and the balance never
 * goes below 0.00.
 */
class HardCase4ConcurrentPaymentsIT extends HardCaseTestBase {

    @Test
    void twoPaymentsOn400OneIsHeldAndTheOtherRejected() throws Exception {
        AccountView sara = customerWith("400.00");

        List<PaymentResult> results = atTheSameMoment(List.of(
                () -> pay(sara, "350.00", "A"),
                () -> pay(sara, "350.00", "B")));

        assertThat(results).extracting(PaymentResult::status).containsExactlyInAnyOrder("COMPLETED", "REJECTED");
        assertThat(results).filteredOn(r -> r.status().equals("REJECTED")).singleElement()
                .satisfies(r -> assertThat(r.message()).startsWith("Insufficient funds"));
        assertThat(available(sara)).isEqualTo(Money.egp("47.50"));
    }

    @Test
    void moneyHeldByAnUnknownPaymentCannotBeSpentAgain() throws Exception {
        BILLER.answer = BillerResult.timeout();
        AccountView sara = customerWith("400.00");

        List<PaymentResult> results = atTheSameMoment(List.of(
                () -> pay(sara, "350.00", "A"),
                () -> pay(sara, "350.00", "B")));

        assertThat(results).extracting(PaymentResult::status).containsExactlyInAnyOrder("UNKNOWN", "REJECTED");
        assertThat(available(sara)).isEqualTo(Money.egp("47.50"));
        assertThat(balances.getBalance(sara.walletId()).held()).isEqualTo(Money.egp("352.50"));
    }

    @Test
    void fivePaymentsOn1000ExactlyTwoFit() throws Exception {
        AccountView sara = customerWith("1000.00");
        List<Callable<PaymentResult>> payments = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String key = "P" + i;
            payments.add(() -> pay(sara, "350.00", key));
        }

        List<PaymentResult> results = atTheSameMoment(payments);

        assertThat(results).filteredOn(r -> r.status().equals("COMPLETED")).hasSize(2);
        assertThat(results).filteredOn(r -> r.status().equals("REJECTED")).hasSize(3);
        // 1000.00 - 2 x 352.50
        assertThat(available(sara)).isEqualTo(Money.egp("295.00"));
        assertThat(jdbc.queryForObject("select min(running) from (select sum(amount) over (order by created_at,"
                + " id rows unbounded preceding) as running from wallet.ledger_entries where wallet_id = ?) t",
                java.math.BigDecimal.class, sara.walletId())).isNotNegative();
    }
}
