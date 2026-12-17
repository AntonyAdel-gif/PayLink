package com.paylink.fraud.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.fraud.port.in.ManageLimitsUseCase;
import com.paylink.fraud.port.in.dto.LimitsView;
import com.paylink.fraud.port.in.dto.UpdateLimitsCommand;

/** FR-24: an admin reads and changes the limits (web layer only, no database). */
@WebMvcTest(LimitsAdminController.class)
class LimitsAdminControllerTest {

    private static final UUID ADMIN = UUID.fromString("99999999-0000-0000-0000-000000000001");
    private static final LimitsView SECTION_TWO_SIX = new LimitsView(Money.egp("5000.00"), Money.egp("30000.00"),
            Money.egp("5.00"), Money.egp("10000.00"), 5, Duration.ofSeconds(60), Duration.ofMinutes(10));
    private static final String BODY = "{\"basicDailyLimit\":5000.00,\"verifiedDailyLimit\":30000.00,"
            + "\"minSinglePayment\":5.00,\"maxSinglePayment\":10000.00,\"velocityMaxPayments\":5,"
            + "\"velocityWindowSeconds\":60,\"velocityBlockSeconds\":600}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ManageLimitsUseCase manageLimits;

    @Test
    void showsTheLimitsWithDurationsInSeconds() throws Exception {
        given(manageLimits.getLimits()).willReturn(SECTION_TWO_SIX);

        mockMvc.perform(get("/api/v1/admin/limits"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basicDailyLimit.amount").value(5000.00))
                .andExpect(jsonPath("$.velocityMaxPayments").value(5))
                .andExpect(jsonPath("$.velocityWindowSeconds").value(60))
                .andExpect(jsonPath("$.velocityBlockSeconds").value(600));
    }

    @Test
    void changesTheLimits() throws Exception {
        given(manageLimits.updateLimits(any())).willReturn(SECTION_TWO_SIX);

        mockMvc.perform(put("/api/v1/admin/limits")
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxSinglePayment.amount").value(10000.00));

        verify(manageLimits).updateLimits(new UpdateLimitsCommand(SECTION_TWO_SIX, ADMIN));
    }

    @Test
    void rejectsABodyWithAMissingValue() throws Exception {
        mockMvc.perform(put("/api/v1/admin/limits")
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("\"velocityMaxPayments\":5,", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void reportsLimitsThatMakeNoSenseAs422() throws Exception {
        given(manageLimits.updateLimits(any()))
                .willThrow(new DomainException("INVALID_LIMITS", "the minimum single payment is above the maximum"));

        mockMvc.perform(put("/api/v1/admin/limits")
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_LIMITS"));
    }
}
