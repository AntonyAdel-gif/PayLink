package com.paylink.fees.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

/** During [startDate, endDate] the fee is 0 for one biller. */
public record PromotionView(UUID id, UUID billerId, LocalDate startDate, LocalDate endDate) {
}
