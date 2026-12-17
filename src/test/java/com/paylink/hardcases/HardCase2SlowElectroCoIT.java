package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paylink.billerintegration.BillerAdapterFactory;
import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * Hard case 2 (FR-13, US-13): ElectroCo takes 12 seconds to answer. The real ElectroCo adapter gives up after the
 * 10-second biller timeout (brief 2.6), the payment becomes Unknown, the customer is told it is being processed,
 * and the money stays held: it is never refunded while the answer is not known.
 */
class HardCase2SlowElectroCoIT extends HardCaseTestBase {

    private static final Duration ELECTROCO_ANSWERS_AFTER = Duration.ofSeconds(12);

    @Autowired
    BillerAdapterFactory realBillers;

    @Test
    void electroCoTakes12SecondsSoThePaymentIsUnknownAndTheMoneyStaysHeld() {
        BILLER_HTTP.answer("/api/v1/payments", 200, "application/json",
                "{\"status\":\"PAID\",\"receiptNumber\":\"ELC-LATE\"}", ELECTROCO_ANSWERS_AFTER);
        BILLER.forward = realBillers.forBiller("ELECTROCO");
        AccountView sara = customerWith("1000.00");

        Instant start = Instant.now();
        PaymentResult result = pay(sara, "350.00", "HC2-1");
        Duration waited = Duration.between(start, Instant.now());

        // the 10-second rule decided, not the 12-second answer
        assertThat(waited).isGreaterThanOrEqualTo(Duration.ofSeconds(10)).isLessThan(ELECTROCO_ANSWERS_AFTER);
        assertThat(BILLER_HTTP.callsTo("/api/v1/payments")).isEqualTo(1);

        // payment Unknown, customer told it is being processed
        assertThat(result.status()).isEqualTo("UNKNOWN");
        assertThat(result.message()).isEqualTo("Your payment is being processed");
        assertThat(paymentStatus(result.reference())).isEqualTo("UNKNOWN");

        // money stays held: 350.00 + 2.50 fee moved from available to held, nothing refunded
        assertThat(available(sara)).isEqualTo(Money.egp("647.50"));
        assertThat(held(sara)).isEqualTo(Money.egp("352.50"));

        // the SMS says the same, through the payment.unknown event
        assertThat(smsBodies(result.reference(), 1)).singleElement().asString().contains(result.reference())
                .contains("is being processed");

        // a re-query is planned (after 1 minute), so the payment is not forgotten
        assertThat(jdbc.queryForObject("select count(*) from payment.payments where reference = ?"
                + " and next_requery_at is not null", Integer.class, result.reference())).isEqualTo(1);
    }
}
