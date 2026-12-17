package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.paylink.billerintegration.BillerIntegrationProperties;
import com.paylink.billerintegration.electroco.ElectroCoAdapter;
import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * Phase 2 change request (brief 2.4): ElectroCo API v2 renames fields, sends amounts in piasters and signs every
 * request. A customer pays an electricity bill through the unchanged Payment, Wallet and Fees modules while the
 * ElectroCo adapter runs with {@code api-version: v2}: the only switch is configuration.
 */
class ElectroCoV2ChangeRequestIT extends HardCaseTestBase {

    private static final String SECRET = "electroco-test-secret";

    @Autowired
    BillerIntegrationProperties configured;

    @Test
    void aPaymentGoesThroughElectroCoV2InPiastersWithASignedRequest() throws GeneralSecurityException {
        BILLER_HTTP.answer("/api/v2/payments", 200, "application/json", """
                {"invoice_no":"INV-1","payment_ref":"x","state":"SETTLED","receipt_no":"ELC2-000001",\
                "decline_code":null}""", Duration.ZERO);
        BILLER.forward = new ElectroCoAdapter(v2(configured), Clock.systemUTC());
        AccountView sara = customerWith("1000.00");

        PaymentResult paid = pay(sara, "350.00", "CR-V2-1");

        assertThat(paid.status()).isEqualTo("COMPLETED");
        assertThat(available(sara)).isEqualTo(Money.egp("647.50"));
        StubBillerHttp.Received sent = BILLER_HTTP.lastRequest("/api/v2/payments");
        assertThat(sent.body()).contains("\"payment_ref\":\"" + paid.reference() + "\"",
                "\"meter_id\":\"12345678\"", "\"amount_piasters\":35000");
        assertThat(sent.signature()).isEqualTo(hmac("POST\n/api/v2/payments\n" + sent.timestamp() + "\n"
                + sent.body()));
        assertThat(BILLER_HTTP.callsTo("/api/v1/payments")).isZero();
    }

    /** The configured settings with only the change-request switch flipped, as in application.yml. */
    private static BillerIntegrationProperties v2(BillerIntegrationProperties p) {
        BillerIntegrationProperties.ElectroCo e = p.electroco();
        return new BillerIntegrationProperties(p.liveTimeout(), p.maxConcurrentCalls(),
                new BillerIntegrationProperties.ElectroCo(e.baseUrl(), "v2", SECRET, e.timeout(),
                        e.maxConcurrentCalls()), p.aquaco(), p.topupnet());
    }

    private static String hmac(String text) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }
}
