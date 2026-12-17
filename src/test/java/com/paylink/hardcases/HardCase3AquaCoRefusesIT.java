package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paylink.billerintegration.BillerAdapterFactory;
import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.SearchPaymentUseCase;
import com.paylink.payment.port.in.dto.PaymentDetailsView;
import com.paylink.payment.port.in.dto.PaymentHistoryView;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * Hard case 3 (FR-12, FR-22): AquaCo refuses with its own error code. The real AquaCo adapter reads the SOAP answer
 * (E102: amount above the bill), the payment becomes Failed, the hold is released (Refunded), and the customer gets
 * an SMS that says why in plain words.
 */
class HardCase3AquaCoRefusesIT extends HardCaseTestBase {

    /** The seeded AquaCo water service (V5): field accountNumber, fixed fee 2.50. */
    private static final UUID WATER = UUID.fromString("22222222-0000-0000-0000-000000000002");
    private static final String CLEAR_REASON = "AquaCo refused the payment: the amount is above the outstanding bill";

    @Autowired
    BillerAdapterFactory realBillers;

    @Autowired
    SearchPaymentUseCase search;

    @Test
    void aquaCoRefusesWithE102SoThePaymentFailsTheHoldIsReleasedAndTheSmsSaysWhy() {
        BILLER_HTTP.answer("/soap/billing", 200, "text/xml; charset=utf-8", """
                <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/" \
                xmlns:aq="http://aquaco.example/billing"><soap:Body><aq:PayBillResponse>\
                <aq:ResultCode>E102</aq:ResultCode>\
                <aq:ResultMessage>Amount exceeds outstanding balance</aq:ResultMessage>\
                </aq:PayBillResponse></soap:Body></soap:Envelope>""", Duration.ofMillis(200));
        BILLER.forward = realBillers.forBiller("AQUACO");
        AccountView karim = customerWith("1000.00");

        PaymentResult result = pay(karim, WATER, Map.of("accountNumber", "AQ-100200"), "400.00", "HC3-1");

        // Failed, then the hold released: the final state is Refunded
        assertThat(result.status()).isEqualTo("REFUNDED");
        assertThat(result.message()).isEqualTo("Payment failed: " + CLEAR_REASON
                + " (E102). The held money was returned to your wallet");
        PaymentDetailsView details = search.findByReference(result.reference()).orElseThrow();
        assertThat(details.history()).extracting(PaymentHistoryView::toStatus)
                .containsSubsequence("SENT_TO_BILLER", "FAILED", "REFUNDED");

        // the hold is released: every piaster is back, nothing is held
        assertThat(available(karim)).isEqualTo(Money.egp("1000.00"));
        assertThat(held(karim)).isEqualTo(Money.egp("0.00"));

        // the customer gets an SMS with the clear reason, and one saying the money is back
        assertThat(smsBodies(result.reference(), 2))
                .anySatisfy(sms -> assertThat(sms).contains("failed").contains(CLEAR_REASON))
                .anySatisfy(sms -> assertThat(sms).contains("was returned to your wallet"));
    }
}
