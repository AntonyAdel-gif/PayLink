package com.paylink.catalog.adapter.in.web;

import com.paylink.catalog.port.in.GetServiceDetailsUseCase;
import com.paylink.catalog.port.in.ListBillersUseCase;
import com.paylink.catalog.port.in.dto.BillerView;
import com.paylink.catalog.port.in.dto.ServiceView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** FR-7: the billers and services a customer can pay, with the fields each one needs. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Biller catalog")
public class CatalogController {

    private final ListBillersUseCase listBillers;
    private final GetServiceDetailsUseCase getServiceDetails;

    public CatalogController(ListBillersUseCase listBillers, GetServiceDetailsUseCase getServiceDetails) {
        this.listBillers = listBillers;
        this.getServiceDetails = getServiceDetails;
    }

    @GetMapping("/billers")
    @Operation(summary = "List active billers")
    public List<BillerView> listBillers() {
        return listBillers.listActiveBillers();
    }

    @GetMapping("/billers/{billerId}/services")
    @Operation(summary = "List a biller's active services and their required fields")
    public List<ServiceView> listServices(@PathVariable UUID billerId) {
        return listBillers.listActiveServices(billerId);
    }

    @GetMapping("/services/{serviceId}")
    @Operation(summary = "One service with its limits and required fields")
    public ServiceView getService(@PathVariable UUID serviceId) {
        return getServiceDetails.getService(serviceId);
    }
}
