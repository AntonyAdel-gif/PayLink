package com.paylink.fees.adapter.in.web;

import com.paylink.fees.port.in.ManageFeeRulesUseCase;
import com.paylink.fees.port.in.dto.CreatePromotionCommand;
import com.paylink.fees.port.in.dto.FeeRuleView;
import com.paylink.fees.port.in.dto.PromotionView;
import com.paylink.fees.port.in.dto.SetFeeRuleCommand;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** FR-24: an admin changes fee rules and promotions without redeploying. Every change is audited. */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Fees (admin)")
public class FeeAdminController {

    private final ManageFeeRulesUseCase manageFeeRules;

    public FeeAdminController(ManageFeeRulesUseCase manageFeeRules) {
        this.manageFeeRules = manageFeeRules;
    }

    @GetMapping("/fee-rules")
    @Operation(summary = "List the fee rules admins set (services without one use the default of their category)")
    public List<FeeRuleView> listFeeRules() {
        return manageFeeRules.listFeeRules();
    }

    @PutMapping("/fee-rules/{serviceId}")
    @Operation(summary = "Set the fee rule of a service; the next payment uses it")
    public FeeRuleView setFeeRule(@PathVariable UUID serviceId, @RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody FeeRuleRequest request) {
        return manageFeeRules.setFeeRule(new SetFeeRuleCommand(request.toView(serviceId), actorId));
    }

    @GetMapping("/promotions")
    @Operation(summary = "List zero-fee promotions")
    public List<PromotionView> listPromotions() {
        return manageFeeRules.listPromotions();
    }

    @PostMapping("/promotions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Start a zero-fee promotion for one biller")
    public PromotionView createPromotion(@RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody PromotionRequest request) {
        return manageFeeRules.createPromotion(
                new CreatePromotionCommand(request.billerId(), request.startDate(), request.endDate(), actorId));
    }
}
