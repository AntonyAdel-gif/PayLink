package com.paylink.catalog.adapter.in.web;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.catalog.port.in.GetServiceDetailsUseCase;
import com.paylink.catalog.port.in.ListBillersUseCase;
import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.catalog.port.in.dto.BillerView;
import com.paylink.catalog.port.in.dto.RequiredFieldView;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** FR-7: what a customer can pay (web layer only, no database). */
@WebMvcTest(CatalogController.class)
class CatalogControllerTest {

    private static final UUID ELECTROCO = UUID.fromString("11111111-0000-0000-0000-000000000001");
    private static final UUID ELECTRICITY = UUID.fromString("22222222-0000-0000-0000-000000000001");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListBillersUseCase listBillers;

    @MockitoBean
    private GetServiceDetailsUseCase getServiceDetails;

    private final ServiceView electricity = new ServiceView(ELECTRICITY, ELECTROCO, "ELECTROCO", "Electricity bill",
            BillerCategory.ELECTRICITY, Money.egp("5.00"), Money.egp("10000.00"), true,
            List.of(new RequiredFieldView("meterNumber", "Meter number", "STRING", true)));

    @Test
    void listsActiveBillers() throws Exception {
        given(listBillers.listActiveBillers()).willReturn(List.of(
                new BillerView(ELECTROCO, "ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY, "REST_JSON", true)));

        mockMvc.perform(get("/api/v1/billers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("ELECTROCO"))
                .andExpect(jsonPath("$[0].category").value("ELECTRICITY"));
    }

    @Test
    void listsAServicesFormFields() throws Exception {
        given(listBillers.listActiveServices(ELECTROCO)).willReturn(List.of(electricity));

        mockMvc.perform(get("/api/v1/billers/{billerId}/services", ELECTROCO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requiredFields[0].name").value("meterNumber"))
                .andExpect(jsonPath("$[0].requiredFields[0].label").value("Meter number"));
    }

    @Test
    void returnsOneService() throws Exception {
        given(getServiceDetails.getService(ELECTRICITY)).willReturn(electricity);

        mockMvc.perform(get("/api/v1/services/{serviceId}", ELECTRICITY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minAmount.amount").value(5.00));
    }

    @Test
    void anUnknownServiceIs404() throws Exception {
        UUID unknown = UUID.randomUUID();
        given(getServiceDetails.getService(unknown)).willThrow(new NotFoundException("Service", unknown));

        mockMvc.perform(get("/api/v1/services/{serviceId}", unknown))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SERVICE_NOT_FOUND"));
    }
}
