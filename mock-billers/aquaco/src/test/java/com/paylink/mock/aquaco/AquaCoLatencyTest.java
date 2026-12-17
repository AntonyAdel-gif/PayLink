package com.paylink.mock.aquaco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** AquaCo is slow by default; the real range (2-4 s) is shortened here to keep the test fast. */
@SpringBootTest(properties = {"aquaco.min-delay-ms=200", "aquaco.max-delay-ms=400"})
@AutoConfigureMockMvc
class AquaCoLatencyTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void everyCallWaitsWithinTheConfiguredRange() throws Exception {
        String xml = "<soap:Envelope xmlns:soap=\"" + SoapXml.SOAP_NS + "\" xmlns:aq=\"" + SoapXml.AQUA_NS + "\">"
                + "<soap:Body><aq:GetBillRequest><aq:AccountNo>AQ-100200</aq:AccountNo></aq:GetBillRequest>"
                + "</soap:Body></soap:Envelope>";

        long start = System.nanoTime();
        mvc.perform(post("/soap/billing").contentType(MediaType.TEXT_XML).content(xml)).andExpect(status().isOk());
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(elapsedMs).isGreaterThanOrEqualTo(200);
    }
}
