package com.paylink.fees.adapter.in.web;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.common.domain.Money;
import com.paylink.fees.port.in.CalculateFeeUseCase;
import com.paylink.fees.port.in.dto.FeeQuery;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** US-9: the customer sees amount, fee and total before paying. */
@WebMvcTest(FeeQuoteController.class)
class FeeQuoteControllerTest {

    private static final UUID SERVICE = UUID.fromString("22222222-0000-0000-0000-000000000001");
    private static final UUID BILLER = UUID.fromString("11111111-0000-0000-0000-000000000001");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CalculateFeeUseCase calculateFee;

    @Test
    void returnsAmountFeeAndTotal() throws Exception {
        given(calculateFee.calculateFee(new FeeQuery(SERVICE, BILLER, Money.egp("350.00"), null)))
                .willReturn(Money.egp("2.50"));

        mockMvc.perform(get("/api/v1/fees/quote")
                        .param("serviceId", SERVICE.toString())
                        .param("billerId", BILLER.toString())
                        .param("amount", "350.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount.amount").value(350.00))
                .andExpect(jsonPath("$.fee.amount").value(2.50))
                .andExpect(jsonPath("$.total.amount").value(352.50));
    }
}
