package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * Hard case 1 (FR-10, US-10): the app times out and sends the same payment again with the same Idempotency-Key.
 * No second payment is created, the wallet is charged once, and the original result is returned.
 */
class HardCase1DuplicateRequestIT extends HardCaseTestBase {

    @Test
    void repeatedRequestReturnsTheFirstResultAndChargesOnce() {
        AccountView sara = customerWith("1000.00");

        PaymentResult first = pay(sara, "350.00", "K1");
        PaymentResult again = pay(sara, "350.00", "K1");

        assertThat(first.status()).isEqualTo("COMPLETED");
        assertThat(again.replayed()).isTrue();
        assertThat(again.reference()).isEqualTo(first.reference());
        assertThat(again.status()).isEqualTo("COMPLETED");
        assertThat(paymentsOf(sara)).isEqualTo(1);
        // debited 352.50 once, not 705.00
        assertThat(available(sara)).isEqualTo(Money.egp("647.50"));
    }

    @Test
    void tenCopiesAtTheSameMomentCreateOnePayment() throws Exception {
        AccountView sara = customerWith("1000.00");
        List<Callable<PaymentResult>> copies = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            copies.add(() -> pay(sara, "350.00", "K-RETRY"));
        }

        List<PaymentResult> results = atTheSameMoment(copies);

        assertThat(results).extracting(PaymentResult::reference).containsOnly(results.getFirst().reference());
        assertThat(results).filteredOn(r -> !r.replayed()).hasSize(1);
        assertThat(paymentsOf(sara)).isEqualTo(1);
        assertThat(available(sara)).isEqualTo(Money.egp("647.50"));
        assertThat(jdbc.queryForObject("select count(*) from wallet.holds where payment_reference = ?",
                Integer.class, results.getFirst().reference())).isEqualTo(1);
    }

    @Test
    void theSameKeyFromAnotherCustomerIsAnotherPayment() {
        AccountView sara = customerWith("1000.00");
        AccountView omar = customerWith("1000.00");

        PaymentResult saras = pay(sara, "350.00", "K1");
        PaymentResult omars = pay(omar, "350.00", "K1");

        assertThat(omars.replayed()).isFalse();
        assertThat(omars.reference()).isNotEqualTo(saras.reference());
    }

    @Test
    void theCompletedEventIsWrittenOnceToTheOutbox() {
        AccountView sara = customerWith("1000.00");

        PaymentResult first = pay(sara, "350.00", "K1");
        pay(sara, "350.00", "K1");

        assertThat(jdbc.queryForObject("select count(*) from payment.outbox_events where event_type ="
                + " 'PaymentCompleted' and payload like ?", Integer.class, "%" + first.reference() + "%"))
                .isEqualTo(1);
    }
}
