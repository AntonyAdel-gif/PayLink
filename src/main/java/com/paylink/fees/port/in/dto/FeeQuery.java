package com.paylink.fees.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** Input for a fee calculation. {@code date} decides whether a promotion applies. */
public record FeeQuery(UUID serviceId, UUID billerId, Money amount, LocalDate date) {
}
