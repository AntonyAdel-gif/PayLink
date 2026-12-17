package com.paylink.billerintegration.electroco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.paylink.billerintegration.StubBiller;
import com.paylink.billerintegration.TestProperties;
import com.paylink.common.domain.Money;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryException;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerOutcome;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;

class ElectroCoAdapterTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC);
    private static final BillerPaymentRequest PAYMENT = new BillerPaymentRequest("PL-1001", "ELECTROCO",
            "1234567890", Map.of("meterNumber", "1234567890"), Money.egp("350.00"));

    private StubBiller stub;

    @BeforeEach
    void startStub() throws IOException {
        stub = new StubBiller();
    }

    @AfterEach
    void stopStub() {
        stub.close();
    }

    private ElectroCoAdapter adapter(String version) {
        return new ElectroCoAdapter(TestProperties.electroco(stub.baseUrl(), version), CLOCK);
    }

    @Nested
    class V1 {

        @Test
        void inquiryTranslatesTheBill() {
            stub.json("GET", "/api/v1/bills/1234567890", 200, """
                    {"meterNumber":"1234567890","customerName":"Sara Ahmed","amountDue":350.00,
                     "billNumber":"EC-BILL-1","dueDate":"2026-12-31"}""");

            BillInfo bill = adapter("v1").inquire(new BillInquiryRequest("ELECTROCO",
                    Map.of("meterNumber", "1234567890")));

            assertThat(bill).isEqualTo(new BillInfo("1234567890", "Sara Ahmed", Money.egp("350.00"), "EC-BILL-1"));
        }

        @Test
        void unknownMeterIsBillNotFound() {
            stub.json("GET", "/api/v1/bills/999", 404, "{\"errorCode\":\"METER_NOT_FOUND\",\"message\":\"No meter\"}");

            assertThatThrownBy(() -> adapter("v1").inquire(new BillInquiryRequest("ELECTROCO",
                    Map.of("meterNumber", "999"))))
                    .isInstanceOfSatisfying(BillInquiryException.class,
                            ex -> assertThat(ex.getCode()).isEqualTo("BILL_NOT_FOUND"));
        }

        @Test
        void paidPaymentSendsPoundsAndReturnsTheReceipt() {
            stub.json("POST", "/api/v1/payments", 200,
                    "{\"reference\":\"PL-1001\",\"status\":\"PAID\",\"receiptNumber\":\"EC-000001\"}");

            BillerResult result = adapter("v1").pay(PAYMENT);

            assertThat(result).isEqualTo(BillerResult.paid("EC-000001"));
            assertThat(stub.last().body()).contains("\"reference\":\"PL-1001\"", "\"meterNumber\":\"1234567890\"",
                    "\"amount\":350.00");
        }

        @Test
        void refusalKeepsElectroCosCode() {
            stub.json("POST", "/api/v1/payments", 422, """
                    {"reference":"PL-1001","status":"REFUSED","errorCode":"ACCOUNT_SUSPENDED",
                     "message":"Account suspended"}""");

            BillerResult result = adapter("v1").pay(PAYMENT);

            assertThat(result.outcome()).isEqualTo(BillerOutcome.REFUSED);
            assertThat(result.errorCode()).isEqualTo("ACCOUNT_SUSPENDED");
            assertThat(result.message()).contains("Account suspended");
        }

        @Test
        void downIsARefusalBecauseNothingWasTaken() {
            stub.json("POST", "/api/v1/payments", 503, "{\"errorCode\":\"SERVICE_UNAVAILABLE\",\"message\":\"down\"}");

            assertThat(adapter("v1").pay(PAYMENT))
                    .isEqualTo(BillerResult.refused("BILLER_UNAVAILABLE",
                            "ElectroCo is unavailable, the payment was not taken"));
        }

        @Test
        void slowerThanTheTimeoutIsNoAnswer() {
            stub.reply("POST", "/api/v1/payments", new StubBiller.Reply(200, "application/json",
                    "{\"status\":\"PAID\",\"receiptNumber\":\"EC-1\"}", 2000));

            long start = System.nanoTime();
            BillerResult result = adapter("v1").pay(PAYMENT);
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;

            assertThat(result.outcome()).isEqualTo(BillerOutcome.TIMEOUT);
            assertThat(elapsedMs).isLessThan(1800);
        }

        @Test
        void serverErrorIsNoAnswerNotARefusal() {
            stub.json("POST", "/api/v1/payments", 500, "oops");

            assertThat(adapter("v1").pay(PAYMENT).outcome()).isEqualTo(BillerOutcome.TIMEOUT);
        }

        @Test
        void requeryOfAPaymentElectroCoNeverGotIsARefusal() {
            stub.json("GET", "/api/v1/payments/PL-1001", 404, "{\"errorCode\":\"PAYMENT_NOT_FOUND\"}");

            BillerResult result = adapter("v1").queryStatus("PL-1001");

            assertThat(result.outcome()).isEqualTo(BillerOutcome.REFUSED);
            assertThat(result.errorCode()).isEqualTo("NOT_RECEIVED");
        }

        @Test
        void requeryOfAPaidPaymentIsPaid() {
            stub.json("GET", "/api/v1/payments/PL-1001", 200, "{\"status\":\"PAID\",\"receiptNumber\":\"EC-7\"}");

            assertThat(adapter("v1").queryStatus("PL-1001")).isEqualTo(BillerResult.paid("EC-7"));
        }
    }

    @Nested
    class V2 {

        @Test
        void inquiryIsSignedAndConvertsPiastersToPounds() {
            stub.json("GET", "/api/v2/bills", 200, """
                    {"meter_id":"1234567890","holder_name":"Sara Ahmed","due_amount_piasters":35050,
                     "invoice_no":"EC-BILL-1"}""");

            BillInfo bill = adapter("v2").inquire(new BillInquiryRequest("ELECTROCO",
                    Map.of("meterNumber", "1234567890")));

            assertThat(bill.amountDue()).isEqualTo(Money.egp("350.50"));
            StubBiller.Received request = stub.last();
            assertThat(request.uri()).isEqualTo("/api/v2/bills?meter_id=1234567890");
            assertThat(request.header("X-ElectroCo-Timestamp")).isEqualTo("1797501600");
            assertThat(request.header("X-ElectroCo-Signature")).isEqualTo(new ElectroCoSigner("test-secret")
                    .sign("GET", "/api/v2/bills?meter_id=1234567890", "1797501600", ""));
        }

        @Test
        void paymentSendsPiastersAndSignsTheExactBody() {
            stub.json("POST", "/api/v2/payments", 200, "{\"state\":\"SETTLED\",\"receipt_no\":\"EC-000009\"}");

            BillerResult result = adapter("v2").pay(PAYMENT);

            assertThat(result).isEqualTo(BillerResult.paid("EC-000009"));
            StubBiller.Received request = stub.last();
            assertThat(request.body()).isEqualTo(
                    "{\"payment_ref\":\"PL-1001\",\"meter_id\":\"1234567890\",\"amount_piasters\":35000}");
            assertThat(request.header("X-ElectroCo-Signature")).isEqualTo(new ElectroCoSigner("test-secret")
                    .sign("POST", "/api/v2/payments", request.header("X-ElectroCo-Timestamp"), request.body()));
        }

        @Test
        void declinedIsARefusalWithTheDeclineCode() {
            stub.json("POST", "/api/v2/payments", 422,
                    "{\"state\":\"DECLINED\",\"decline_code\":\"ACCOUNT_SUSPENDED\"}");

            BillerResult result = adapter("v2").pay(PAYMENT);

            assertThat(result.outcome()).isEqualTo(BillerOutcome.REFUSED);
            assertThat(result.errorCode()).isEqualTo("ACCOUNT_SUSPENDED");
        }

        @Test
        void unknownMeterInTheV2FormatIsBillNotFound() {
            stub.json("GET", "/api/v2/bills", 404, "{\"error\":{\"code\":\"UNKNOWN_METER\",\"detail\":\"x\"}}");

            assertThatThrownBy(() -> adapter("v2").inquire(new BillInquiryRequest("ELECTROCO",
                    Map.of("meterNumber", "999"))))
                    .isInstanceOfSatisfying(BillInquiryException.class,
                            ex -> assertThat(ex.getCode()).isEqualTo("BILL_NOT_FOUND"));
        }

        @Test
        void piasterConversionIsExact() {
            assertThat(ElectroCoV2Api.toPiasters(Money.egp("1250.75"))).isEqualTo(125075);
            assertThat(ElectroCoV2Api.fromPiasters(5)).isEqualTo(Money.egp("0.05"));
        }
    }

    @Test
    void unsupportedApiVersionFailsAtStartup() {
        assertThatThrownBy(() -> adapter("v3")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("v1 or v2");
    }
}
