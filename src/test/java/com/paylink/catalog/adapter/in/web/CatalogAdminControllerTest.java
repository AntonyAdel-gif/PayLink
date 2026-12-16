package com.paylink.catalog.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.catalog.port.in.ManageBillersUseCase;
import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.catalog.port.in.dto.BillerView;
import com.paylink.catalog.port.in.dto.CreateBillerCommand;
import com.paylink.catalog.port.in.dto.CreateServiceCommand;
import com.paylink.catalog.port.in.dto.RequiredFieldView;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.common.domain.Money;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-6: admin endpoints for billers and services (web layer only, no database). */
@WebMvcTest(CatalogAdminController.class)
class CatalogAdminControllerTest {

    private static final UUID ELECTROCO = UUID.fromString("11111111-0000-0000-0000-000000000001");
    private static final UUID ADMIN = UUID.fromString("99999999-0000-0000-0000-000000000001");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ManageBillersUseCase manageBillers;

    @Test
    void addsABiller() throws Exception {
        given(manageBillers.createBiller(any())).willReturn(
                new BillerView(ELECTROCO, "ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY, "REST_JSON", true));

        mockMvc.perform(post("/api/v1/admin/billers")
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"ELECTROCO\",\"name\":\"ElectroCo\",\"category\":\"ELECTRICITY\","
                                + "\"protocol\":\"REST_JSON\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true));

        verify(manageBillers).createBiller(
                new CreateBillerCommand("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY, "REST_JSON", ADMIN));
    }

    @Test
    void rejectsABillerWithoutACode() throws Exception {
        mockMvc.perform(post("/api/v1/admin/billers")
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ElectroCo\",\"category\":\"ELECTRICITY\",\"protocol\":\"REST_JSON\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void addsAServiceWithAmountsInPounds() throws Exception {
        List<RequiredFieldView> meter = List.of(new RequiredFieldView("meterNumber", "Meter number", "STRING", true));
        UUID serviceId = UUID.randomUUID();
        given(manageBillers.createService(any())).willReturn(new ServiceView(serviceId, ELECTROCO, "ELECTROCO",
                "electricity", BillerCategory.ELECTRICITY, Money.egp("5.00"), Money.egp("10000.00"), true, meter));

        mockMvc.perform(post("/api/v1/admin/services")
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billerId\":\"" + ELECTROCO + "\",\"name\":\"electricity\",\"minAmount\":5.00,"
                                + "\"maxAmount\":10000.00,\"requiredFields\":[{\"name\":\"meterNumber\","
                                + "\"label\":\"Meter number\",\"dataType\":\"STRING\",\"required\":true}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(serviceId.toString()));

        verify(manageBillers).createService(new CreateServiceCommand(ELECTROCO, "electricity", Money.egp("5.00"),
                Money.egp("10000.00"), meter, ADMIN));
    }

    @Test
    void disablesABiller() throws Exception {
        given(manageBillers.setBillerActive(ELECTROCO, false, ADMIN)).willReturn(
                new BillerView(ELECTROCO, "ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY, "REST_JSON", false));

        mockMvc.perform(put("/api/v1/admin/billers/{billerId}/active", ELECTROCO)
                        .header("X-User-Id", ADMIN.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }
}
