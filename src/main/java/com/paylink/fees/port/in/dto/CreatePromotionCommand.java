package com.paylink.fees.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Start a zero-fee promotion for one biller (configurable start and end dates). */
public record CreatePromotionCommand(
        @NotNull UUID billerId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        UUID actorId) {
}
