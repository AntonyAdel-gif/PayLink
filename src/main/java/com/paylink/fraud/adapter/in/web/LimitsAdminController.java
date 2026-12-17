package com.paylink.fraud.adapter.in.web;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.fraud.port.in.ManageLimitsUseCase;
import com.paylink.fraud.port.in.dto.UpdateLimitsCommand;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** FR-24: an admin changes the payment limits and the velocity rule without redeploying. Changes are audited. */
@RestController
@RequestMapping("/api/v1/admin/limits")
@Tag(name = "Fraud limits (admin)")
public class LimitsAdminController {

    private final ManageLimitsUseCase manageLimits;

    public LimitsAdminController(ManageLimitsUseCase manageLimits) {
        this.manageLimits = manageLimits;
    }

    @GetMapping
    @Operation(summary = "The current limits: the ones an admin set, or the configured defaults")
    public LimitsResponse getLimits() {
        return LimitsResponse.of(manageLimits.getLimits());
    }

    @PutMapping
    @Operation(summary = "Replace all limits; the next payment uses them")
    public LimitsResponse updateLimits(@RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody LimitsRequest request) {
        return LimitsResponse.of(manageLimits.updateLimits(new UpdateLimitsCommand(request.toView(), actorId)));
    }
}
