package com.paylink.billerintegration.aquaco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

class AquaCoAdapterTest {

    private static final String PATH = "/soap/billing";
    private static final BillerPaymentRequest PAYMENT = new BillerPaymentRequest("PL-3001", "AQUACO", "AQ-100200",
            Map.of("accountNumber", "AQ-100200"), Money.egp("85.40"));

    private StubBiller stub;
    private AquaCoAdapter adapter;

    @BeforeEach
    void start() throws IOException {
        stub = new StubBiller();
        adapter = new AquaCoAdapter(TestProperties.aquaco(stub.baseUrl()));
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private static String envelope(String operation, String fields) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<soap:Envelope xmlns:soap=\"" + AquaCoSoap.SOAP_NS + "\" xmlns:aq=\"" + AquaCoSoap.AQUA_NS + "\">"
                + "<soap:Body><aq:" + operation + ">" + fields + "</aq:" + operation + "></soap:Body></soap:Envelope>";
    }

    private static String fault(String faultCode, String errorCode) {
        return "<soap:Envelope xmlns:soap=\"" + AquaCoSoap.SOAP_NS + "\" xmlns:aq=\"" + AquaCoSoap.AQUA_NS + "\">"
                + "<soap:Body><soap:Fault><faultcode>soap:" + faultCode + "</faultcode>"
                + "<faultstring>boom</faultstring><detail><aq:ErrorCode>" + errorCode + "</aq:ErrorCode></detail>"
                + "</soap:Fault></soap:Body></soap:Envelope>";
    }

    @Test
    void inquirySendsASoapRequestAndReadsTheBill() {
        stub.xml(PATH, 200, envelope("GetBillResponse", "<aq:ResultCode>A000</aq:ResultCode>"
                + "<aq:AccountNo>AQ-100200</aq:AccountNo><aq:SubscriberName>Karim Mostafa</aq:SubscriberName>"
                + "<aq:OutstandingAmount>85.40</aq:OutstandingAmount><aq:InvoiceRef>AQ-INV-1</aq:InvoiceRef>"));

        BillInfo bill = adapter.inquire(new BillInquiryRequest("AQUACO", Map.of("accountNumber", "AQ-100200")));

        assertThat(bill).isEqualTo(new BillInfo("AQ-100200", "Karim Mostafa", Money.egp("85.40"), "AQ-INV-1"));
        assertThat(stub.last().header("Content-Type")).startsWith("text/xml");
        assertThat(stub.last().body()).contains("<aq:GetBillRequest><aq:AccountNo>AQ-100200</aq:AccountNo>");
    }

    @Test
    void e101IsBillNotFound() {
        stub.xml(PATH, 200, envelope("GetBillResponse", "<aq:ResultCode>E101</aq:ResultCode>"));

        assertThatThrownBy(() -> adapter.inquire(new BillInquiryRequest("AQUACO", Map.of("accountNumber", "X"))))
                .isInstanceOfSatisfying(BillInquiryException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("BILL_NOT_FOUND"));
    }

    @Test
    void completedPaymentIsPaid() {
        stub.xml(PATH, 200, envelope("PayBillResponse", "<aq:ResultCode>A000</aq:ResultCode>"
                + "<aq:PaymentStatus>COMPLETED</aq:PaymentStatus><aq:ConfirmationNo>AQC-000001</aq:ConfirmationNo>"));

        assertThat(adapter.pay(PAYMENT)).isEqualTo(BillerResult.paid("AQC-000001"));
        assertThat(stub.last().body()).contains("<aq:TransactionId>PL-3001</aq:TransactionId>",
                "<aq:PaidAmount>85.40</aq:PaidAmount>");
    }

    @Test
    void overpaymentIsRefusedWithAquaCosCodeAndAPayLinkMessage() {
        stub.xml(PATH, 200, envelope("PayBillResponse", "<aq:ResultCode>E102</aq:ResultCode>"
                + "<aq:ResultMessage>Amount exceeds outstanding balance</aq:ResultMessage>"));

        BillerResult result = adapter.pay(PAYMENT);

        assertThat(result.outcome()).isEqualTo(BillerOutcome.REFUSED);
        assertThat(result.errorCode()).isEqualTo("E102");
        assertThat(result.message()).isEqualTo(
                "AquaCo refused the payment: the amount is above the outstanding bill");
    }

    @Test
    void unknownRefusalCodeKeepsAquaCosText() {
        stub.xml(PATH, 200, envelope("PayBillResponse", "<aq:ResultCode>E305</aq:ResultCode>"
                + "<aq:ResultMessage>Meter sealed</aq:ResultMessage><aq:PaymentStatus>REJECTED</aq:PaymentStatus>"));

        BillerResult result = adapter.pay(PAYMENT);

        assertThat(result.errorCode()).isEqualTo("E305");
        assertThat(result.message()).isEqualTo("AquaCo refused the payment: Meter sealed");
    }

    @Test
    void downFaultIsARefusalBecauseNothingWasTaken() {
        stub.xml(PATH, 503, fault("Server", "E900"));

        BillerResult result = adapter.pay(PAYMENT);

        assertThat(result.outcome()).isEqualTo(BillerOutcome.REFUSED);
        assertThat(result.errorCode()).isEqualTo("BILLER_UNAVAILABLE");
    }

    @Test
    void unexpectedFaultIsNoAnswer() {
        stub.xml(PATH, 500, fault("Server", "E555"));

        assertThat(adapter.pay(PAYMENT).outcome()).isEqualTo(BillerOutcome.TIMEOUT);
    }

    @Test
    void slowerThanTheTimeoutIsNoAnswer() {
        stub.reply("POST", PATH, new StubBiller.Reply(200, "text/xml", envelope("PayBillResponse",
                "<aq:ResultCode>A000</aq:ResultCode><aq:PaymentStatus>COMPLETED</aq:PaymentStatus>"), 2000));

        assertThat(adapter.pay(PAYMENT).outcome()).isEqualTo(BillerOutcome.TIMEOUT);
    }

    @Test
    void answerWithADoctypeIsRefusedAndTreatedAsNoAnswer() {
        stub.xml(PATH, 200, "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
                + "<soap:Envelope xmlns:soap=\"" + AquaCoSoap.SOAP_NS + "\">"
                + "<soap:Body>&e;</soap:Body></soap:Envelope>");

        assertThat(adapter.pay(PAYMENT).outcome()).isEqualTo(BillerOutcome.TIMEOUT);
    }

    @Test
    void requeryOfAnUnknownTransactionIsNotReceived() {
        stub.xml(PATH, 200, envelope("GetPaymentStatusResponse", "<aq:ResultCode>E104</aq:ResultCode>"));

        BillerResult result = adapter.queryStatus("PL-3001");

        assertThat(result.outcome()).isEqualTo(BillerOutcome.REFUSED);
        assertThat(result.errorCode()).isEqualTo("NOT_RECEIVED");
    }

    @Test
    void requeryOfACompletedPaymentIsPaid() {
        stub.xml(PATH, 200, envelope("GetPaymentStatusResponse", "<aq:ResultCode>A000</aq:ResultCode>"
                + "<aq:PaymentStatus>COMPLETED</aq:PaymentStatus><aq:ConfirmationNo>AQC-9</aq:ConfirmationNo>"));

        assertThat(adapter.queryStatus("PL-3001")).isEqualTo(BillerResult.paid("AQC-9"));
    }

    @Test
    void valuesAreXmlEscaped() {
        assertThat(AquaCoSoap.request("GetBillRequest", Map.of("AccountNo", "<x>&\"")))
                .contains("<aq:AccountNo>&lt;x&gt;&amp;&quot;</aq:AccountNo>");
    }
}
