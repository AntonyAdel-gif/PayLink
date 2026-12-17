package com.paylink.mock.electroco;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.paylink.mock.electroco.v2.HmacSigner;

@SpringBootTest(properties = "electroco.v2.secret=test-secret")
@AutoConfigureMockMvc
class ElectroCoV2ApiTest {

    private static final String SECRET = "test-secret";

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void reset() throws Exception {
        mvc.perform(post("/admin/reset")).andExpect(status().isNoContent());
    }

    @Test
    void signedInquiryReturnsRenamedFieldsAndPiasters() throws Exception {
        mvc.perform(signed(get("/api/v2/bills?meter_id=1234567890"), "GET", "/api/v2/bills?meter_id=1234567890",
                        ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meter_id").value("1234567890"))
                .andExpect(jsonPath("$.due_amount_piasters").value(35000))
                .andExpect(jsonPath("$.holder_name").value("Sara Ahmed"));
    }

    @Test
    void signedPaymentInPiastersIsSettled() throws Exception {
        String body = "{\"payment_ref\":\"PL-2001\",\"meter_id\":\"2345678901\",\"amount_piasters\":12050}";

        mvc.perform(signed(post("/api/v2/payments"), "POST", "/api/v2/payments", body)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SETTLED"))
                .andExpect(jsonPath("$.amount_piasters").value(12050))
                .andExpect(jsonPath("$.receipt_no").value("EC-000001"));
    }

    @Test
    void unsignedRequestIsRejected() throws Exception {
        mvc.perform(get("/api/v2/bills?meter_id=1234567890"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_SIGNATURE"));
    }

    @Test
    void requestWithATamperedBodyIsRejected() throws Exception {
        String signedBody = "{\"payment_ref\":\"PL-2002\",\"meter_id\":\"1234567890\",\"amount_piasters\":100}";
        String sentBody = "{\"payment_ref\":\"PL-2002\",\"meter_id\":\"1234567890\",\"amount_piasters\":99999}";

        mvc.perform(signed(post("/api/v2/payments"), "POST", "/api/v2/payments", signedBody)
                        .contentType(MediaType.APPLICATION_JSON).content(sentBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void oldTimestampIsRejectedEvenWithAValidSignature() throws Exception {
        String old = String.valueOf(Instant.now().minusSeconds(3600).getEpochSecond());
        String path = "/api/v2/bills?meter_id=1234567890";

        mvc.perform(get(path)
                        .header(HmacSigner.TIMESTAMP_HEADER, old)
                        .header(HmacSigner.SIGNATURE_HEADER,
                                HmacSigner.sign(SECRET, HmacSigner.stringToSign("GET", path, old, ""))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void v2ErrorsUseTheV2Format() throws Exception {
        String path = "/api/v2/bills?meter_id=0000000000";

        mvc.perform(signed(get(path), "GET", path, ""))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("UNKNOWN_METER"));
    }

    private static MockHttpServletRequestBuilder signed(MockHttpServletRequestBuilder request, String method,
                                                        String pathAndQuery, String body) {
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        return request
                .header(HmacSigner.TIMESTAMP_HEADER, timestamp)
                .header(HmacSigner.SIGNATURE_HEADER,
                        HmacSigner.sign(SECRET, HmacSigner.stringToSign(method, pathAndQuery, timestamp, body)));
    }
}
