package com.paylink.fees.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.fees.port.in.ManageFeeRulesUseCase;
import com.paylink.fees.port.in.dto.CreatePromotionCommand;
import com.paylink.fees.port.in.dto.FeeRuleView;
import com.paylink.fees.port.in.dto.FeeType;
import com.paylink.fees.port.in.dto.PromotionView;
import com.paylink.fees.port.in.dto.SetFeeRuleCommand;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-24: admin endpoints for fee rules and promotions (web layer only, no database). */
@WebMvcTest(FeeAdminController.class)
class FeeAdminControllerTest {

    private static final UUID SERVICE = UUID.fromString("22222222-0000-0000-0000-000000000001");
    private static final UUID BILLER = UUID.fromString("11111111-0000-0000-0000-000000000002");
    private static final UUID ADMIN = UUID.fromString("99999999-0000-0000-0000-000000000001");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ManageFeeRulesUseCase manageFeeRules;

    @Test
    void setsAFixedFeeRuleForAService() throws Exception {
        FeeRuleView rule = new FeeRuleView(SERVICE, FeeType.FIXED, Money.egp("3.00"), null, null, null, null, null);
        given(manageFeeRules.setFeeRule(any())).willReturn(rule);

        mockMvc.perform(put("/api/v1/admin/fee-rules/{serviceId}", SERVICE)
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"FIXED\",\"fixedAmount\":3.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("FIXED"))
                .andExpect(jsonPath("$.fixedAmount.amount").value(3.00));

        verify(manageFeeRules).setFeeRule(new SetFeeRuleCommand(rule, ADMIN));
    }

    @Test
    void rejectsARuleWithoutAType() throws Exception {
        mockMvc.perform(put("/api/v1/admin/fee-rules/{serviceId}", SERVICE)
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fixedAmount\":3.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void reportsABrokenBusinessRuleAs422() throws Exception {
        given(manageFeeRules.setFeeRule(any()))
                .willThrow(new DomainException("INVALID_FEE_RULE", "percent is required for a PERCENTAGE fee"));

        mockMvc.perform(put("/api/v1/admin/fee-rules/{serviceId}", SERVICE)
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"PERCENTAGE\",\"minimumFee\":1.00}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_FEE_RULE"));
    }

    @Test
    void createsAPromotion() throws Exception {
        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 7);
        UUID id = UUID.randomUUID();
        given(manageFeeRules.createPromotion(any())).willReturn(new PromotionView(id, BILLER, start, end));

        mockMvc.perform(post("/api/v1/admin/promotions")
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billerId\":\"" + BILLER + "\",\"startDate\":\"2026-12-01\","
                                + "\"endDate\":\"2026-12-07\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.startDate").value("2026-12-01"));

        verify(manageFeeRules).createPromotion(new CreatePromotionCommand(BILLER, start, end, ADMIN));
    }

    @Test
    void listsFeeRules() throws Exception {
        given(manageFeeRules.listFeeRules()).willReturn(List.of(
                new FeeRuleView(SERVICE, FeeType.FIXED, Money.egp("2.50"), null, null, null, null, null)));

        mockMvc.perform(get("/api/v1/admin/fee-rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceId").value(SERVICE.toString()));
    }
}
