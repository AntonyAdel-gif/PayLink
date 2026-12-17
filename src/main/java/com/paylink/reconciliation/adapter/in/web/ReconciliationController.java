package com.paylink.reconciliation.adapter.in.web;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.common.domain.NotFoundException;
import com.paylink.reconciliation.port.in.GetReconciliationReportUseCase;
import com.paylink.reconciliation.port.in.RunReconciliationUseCase;
import com.paylink.reconciliation.port.in.dto.ReconciliationReportView;

/** FR-26 and hard case 7: support runs reconciliation for a biller and day, and reads the difference reports. */
@RestController
@RequestMapping("/api/v1/reconciliation")
@Tag(name = "Reconciliation (support)")
public class ReconciliationController {

    private final RunReconciliationUseCase run;
    private final GetReconciliationReportUseCase reports;

    public ReconciliationController(RunReconciliationUseCase run, GetReconciliationReportUseCase reports) {
        this.run = run;
        this.reports = reports;
    }

    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reconcile one biller's settlement file for one day now",
            description = "Reads <biller>-<date>.csv from the settlement-files folder and returns the report.")
    public ReconciliationReportView runNow(@RequestBody RunReconciliationRequest request) {
        return run.run(request.billerCode(), request.settlementDate());
    }

    @GetMapping("/reports/{reportId}")
    @Operation(summary = "One reconciliation report with its differences")
    public ReconciliationReportView report(@PathVariable UUID reportId) {
        return reports.findById(reportId).orElseThrow(() -> new NotFoundException("Reconciliation report", reportId));
    }

    @GetMapping("/reports")
    @Operation(summary = "The reports of one settlement day, newest first")
    public List<ReconciliationReportView> reportsOf(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate settlementDate) {
        return reports.findBySettlementDate(settlementDate);
    }

    /** Body of POST /api/v1/reconciliation/runs, e.g. {"billerCode":"ELECTROCO","settlementDate":"2026-12-15"}. */
    public record RunReconciliationRequest(String billerCode, LocalDate settlementDate) {
    }
}
