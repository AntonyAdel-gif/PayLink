package com.paylink.fraud.port.in.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** FR-24: an admin changes limit values without redeploying. */
public record UpdateLimitsCommand(@NotNull LimitsView limits, UUID actorId) {
}
