package com.paylink.catalog.adapter.in.web;

import com.paylink.catalog.port.in.ManageBillersUseCase;
import com.paylink.catalog.port.in.dto.BillerView;
import com.paylink.catalog.port.in.dto.CreateBillerCommand;
import com.paylink.catalog.port.in.dto.CreateServiceCommand;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.catalog.port.in.dto.UpdateBillerCommand;
import com.paylink.catalog.port.in.dto.UpdateServiceCommand;
import com.paylink.common.domain.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** FR-6: an admin adds, edits and disables billers and services. Every change is audited. */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Biller catalog (admin)")
public class CatalogAdminController {

    private final ManageBillersUseCase manageBillers;

    public CatalogAdminController(ManageBillersUseCase manageBillers) {
        this.manageBillers = manageBillers;
    }

    @PostMapping("/billers")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a biller (active)")
    public BillerView createBiller(@RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody CreateBillerRequest request) {
        return manageBillers.createBiller(new CreateBillerCommand(request.code(), request.name(), request.category(),
                request.protocol(), actorId));
    }

    @PutMapping("/billers/{billerId}")
    @Operation(summary = "Edit a biller's name and protocol")
    public BillerView updateBiller(@PathVariable UUID billerId, @RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody UpdateBillerRequest request) {
        return manageBillers.updateBiller(billerId,
                new UpdateBillerCommand(request.name(), request.protocol(), actorId));
    }

    @PutMapping("/billers/{billerId}/active")
    @Operation(summary = "Enable or disable a biller")
    public BillerView setBillerActive(@PathVariable UUID billerId, @RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody ActiveRequest request) {
        return manageBillers.setBillerActive(billerId, request.active(), actorId);
    }

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a service to a biller (active)")
    public ServiceView createService(@RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody ServiceRequest request) {
        if (request.billerId() == null) {
            throw new IllegalArgumentException("billerId is required");
        }
        return manageBillers.createService(new CreateServiceCommand(request.billerId(), request.name(),
                Money.egp(request.minAmount()), Money.egp(request.maxAmount()), request.fieldsOrEmpty(), actorId));
    }

    @PutMapping("/services/{serviceId}")
    @Operation(summary = "Edit a service's name, limits and required fields")
    public ServiceView updateService(@PathVariable UUID serviceId, @RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody ServiceRequest request) {
        return manageBillers.updateService(serviceId, new UpdateServiceCommand(request.name(),
                Money.egp(request.minAmount()), Money.egp(request.maxAmount()), request.fieldsOrEmpty(), actorId));
    }

    @PutMapping("/services/{serviceId}/active")
    @Operation(summary = "Enable or disable a service")
    public ServiceView setServiceActive(@PathVariable UUID serviceId, @RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody ActiveRequest request) {
        return manageBillers.setServiceActive(serviceId, request.active(), actorId);
    }
}
