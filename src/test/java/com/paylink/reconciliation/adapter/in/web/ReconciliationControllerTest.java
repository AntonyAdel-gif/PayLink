package com.paylink.reconciliation.adapter.in.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.paylink.common.domain.NotFoundException;
import com.paylink.reconciliation.port.in.GetReconciliationReportUseCase;
import com.paylink.reconciliation.port.in.RunReconciliationUseCase;
import com.paylink.reconciliation.port.in.dto.ReconciliationDifferenceView;
import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;

/** Web-layer test of the reconciliation endpoints, with the use cases mocked. */
@WebMvcTest(ReconciliationController.class)
class ReconciliationControllerTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);
    private static final UUID REPORT_ID = UUID.fromString("77777777-0000-0000-0000-000000000001");
    private static final ReconciliationReportView REPORT = new ReconciliationReportView(REPORT_ID, "ELECTROCO", DAY,
            3, List.of(new ReconciliationDifferenceView("PL-1", "STATUS_MISMATCH",
                    "PayLink has REFUNDED but the biller lists it as paid", false)));

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RunReconciliationUseCase run;

    @MockitoBean
    private GetReconciliationReportUseCase reports;

    @Test
    void runningReconciliationReturnsTheReport() throws Exception {
        when(run.run("ELECTROCO", DAY)).thenReturn(REPORT);

        mvc.perform(post("/api/v1/reconciliation/runs").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billerCode\":\"ELECTROCO\",\"settlementDate\":\"2026-12-15\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(REPORT_ID.toString()))
                .andExpect(jsonPath("$.matched").value(3))
                .andExpect(jsonPath("$.differences[0].paymentReference").value("PL-1"))
                .andExpect(jsonPath("$.differences[0].differenceType").value("STATUS_MISMATCH"))
                .andExpect(jsonPath("$.differences[0].reviewed").value(false));
    }

    @Test
    void aMissingSettlementFileIs404() throws Exception {
        when(run.run("AQUACO", DAY)).thenThrow(new NotFoundException("Settlement file", "AQUACO " + DAY));

        mvc.perform(post("/api/v1/reconciliation/runs").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billerCode\":\"AQUACO\",\"settlementDate\":\"2026-12-15\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void aReportIsReadByIdOrByDay() throws Exception {
        when(reports.findById(REPORT_ID)).thenReturn(Optional.of(REPORT));
        when(reports.findBySettlementDate(DAY)).thenReturn(List.of(REPORT));

        mvc.perform(get("/api/v1/reconciliation/reports/" + REPORT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.billerCode").value("ELECTROCO"));
        mvc.perform(get("/api/v1/reconciliation/reports").param("date", "2026-12-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].settlementDate").value("2026-12-15"));
    }

    @Test
    void anUnknownReportIs404() throws Exception {
        when(reports.findById(REPORT_ID)).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/reconciliation/reports/" + REPORT_ID)).andExpect(status().isNotFound());
    }
}
