package com.paylink.fees.port.in.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** FR-24: an admin changes a service's fee rule without redeploying. */
public record SetFeeRuleCommand(@NotNull FeeRuleView rule, UUID actorId) {
}
