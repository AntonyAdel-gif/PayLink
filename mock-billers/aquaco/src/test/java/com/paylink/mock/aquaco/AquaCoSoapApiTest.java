package com.paylink.mock.aquaco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.xpath;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = {"aquaco.min-delay-ms=0", "aquaco.max-delay-ms=0"})
@AutoConfigureMockMvc
class AquaCoSoapApiTest {

    private static final Map<String, String> NS = Map.of(
            "soap", SoapXml.SOAP_NS,
            "aq", SoapXml.AQUA_NS);

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void reset() throws Exception {
        mvc.perform(post("/admin/reset")).andExpect(status().isNoContent());
    }

    @Test
    void getBillReturnsTheOutstandingAmount() throws Exception {
        soap(request("GetBillRequest", "<aq:AccountNo>AQ-100200</aq:AccountNo>"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_XML))
                .andExpect(xpath("//aq:GetBillResponse/aq:ResultCode", NS).string("A000"))
                .andExpect(xpath("//aq:GetBillResponse/aq:OutstandingAmount", NS).string("85.40"))
                .andExpect(xpath("//aq:GetBillResponse/aq:SubscriberName", NS).string("Karim Mostafa"));
    }

    @Test
    void unknownAccountGetsE101() throws Exception {
        soap(request("GetBillRequest", "<aq:AccountNo>AQ-999999</aq:AccountNo>"))
                .andExpect(status().isOk())
                .andExpect(xpath("//aq:ResultCode", NS).string("E101"));
    }

    @Test
    void paymentUpToTheBillIsCompleted() throws Exception {
        soap(pay("PL-3001", "AQ-100200", "85.40"))
                .andExpect(status().isOk())
                .andExpect(xpath("//aq:PayBillResponse/aq:ResultCode", NS).string("A000"))
                .andExpect(xpath("//aq:PayBillResponse/aq:PaymentStatus", NS).string("COMPLETED"))
                .andExpect(xpath("//aq:PayBillResponse/aq:ConfirmationNo", NS).string("AQC-000001"));
    }

    @Test
    void paymentAboveTheBillIsRefusedWithE102() throws Exception {
        soap(pay("PL-3002", "AQ-100200", "85.41"))
                .andExpect(status().isOk())
                .andExpect(xpath("//aq:ResultCode", NS).string("E102"))
                .andExpect(xpath("//aq:ResultMessage", NS).string("Amount exceeds outstanding balance"));
    }

    @Test
    void sameTransactionIdTwiceIsPaidOnce() throws Exception {
        soap(pay("PL-3003", "AQ-100201", "100.00"));
        soap(pay("PL-3003", "AQ-100201", "100.00"))
                .andExpect(xpath("//aq:ConfirmationNo", NS).string("AQC-000001"));
    }

    @Test
    void refuseModeRefusesWithTheConfiguredAquaCoCode() throws Exception {
        mvc.perform(put("/admin/behaviour").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mode\":\"REFUSE\",\"errorCode\":\"E305\"}"));

        soap(pay("PL-3004", "AQ-100200", "10.00"))
                .andExpect(status().isOk())
                .andExpect(xpath("//aq:ResultCode", NS).string("E305"))
                .andExpect(xpath("//aq:PaymentStatus", NS).string("REJECTED"));
    }

    @Test
    void paymentStatusFindsEarlierPaymentsAndE104ForUnknownOnes() throws Exception {
        soap(pay("PL-3005", "AQ-100202", "47.25"));

        soap(request("GetPaymentStatusRequest", "<aq:TransactionId>PL-3005</aq:TransactionId>"))
                .andExpect(xpath("//aq:PaymentStatus", NS).string("COMPLETED"));
        soap(request("GetPaymentStatusRequest", "<aq:TransactionId>PL-NOPE</aq:TransactionId>"))
                .andExpect(xpath("//aq:ResultCode", NS).string("E104"));
    }

    @Test
    void missingFieldIsASoapFault() throws Exception {
        soap(request("PayBillRequest", "<aq:AccountNo>AQ-100200</aq:AccountNo>"))
                .andExpect(status().isInternalServerError())
                .andExpect(xpath("//soap:Fault/faultcode", NS).string("soap:Client"))
                .andExpect(xpath("//soap:Fault/detail/aq:ErrorCode", NS).string("E200"));
    }

    @Test
    void xmlWithADoctypeIsRefused() throws Exception {
        String xxe = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
                + "<soap:Envelope xmlns:soap=\"" + SoapXml.SOAP_NS + "\"><soap:Body>&e;</soap:Body></soap:Envelope>";

        soap(xxe).andExpect(status().isInternalServerError())
                .andExpect(xpath("//soap:Fault/detail/aq:ErrorCode", NS).string("E200"));
    }

    @Test
    void downModeIsAServerFaultWith503() throws Exception {
        mvc.perform(put("/admin/behaviour").contentType(MediaType.APPLICATION_JSON).content("{\"mode\":\"DOWN\"}"));

        soap(request("GetBillRequest", "<aq:AccountNo>AQ-100200</aq:AccountNo>"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(xpath("//soap:Fault/detail/aq:ErrorCode", NS).string("E900"));
    }

    @Test
    void slowModeOverridesTheNormalDelay() throws Exception {
        mvc.perform(put("/admin/behaviour").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mode\":\"SLOW\",\"delayMs\":300}"));

        long start = System.nanoTime();
        soap(request("GetBillRequest", "<aq:AccountNo>AQ-100200</aq:AccountNo>")).andExpect(status().isOk());

        assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(300);
    }

    private ResultActions soap(String xml) throws Exception {
        return mvc.perform(post("/soap/billing").contentType(MediaType.TEXT_XML).content(xml));
    }

    private static String pay(String transactionId, String accountNo, String amount) {
        return request("PayBillRequest", "<aq:TransactionId>" + transactionId + "</aq:TransactionId>"
                + "<aq:AccountNo>" + accountNo + "</aq:AccountNo>"
                + "<aq:PaidAmount>" + amount + "</aq:PaidAmount>");
    }

    private static String request(String operation, String fields) {
        return "<soap:Envelope xmlns:soap=\"" + SoapXml.SOAP_NS + "\" xmlns:aq=\"" + SoapXml.AQUA_NS + "\">"
                + "<soap:Body><aq:" + operation + ">" + fields + "</aq:" + operation + "></soap:Body>"
                + "</soap:Envelope>";
    }
}
