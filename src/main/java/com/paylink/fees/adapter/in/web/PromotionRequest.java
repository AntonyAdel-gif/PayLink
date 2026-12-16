package com.paylink.fees.adapter.in.web;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

/** Body of POST /api/v1/admin/promotions: zero fee for one biller between two dates (both included). */
public record PromotionRequest(@NotNull UUID billerId, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {
}
