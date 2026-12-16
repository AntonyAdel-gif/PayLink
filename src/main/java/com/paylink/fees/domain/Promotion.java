package com.paylink.fees.domain;

import com.paylink.common.domain.DomainException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** From {@code startDate} to {@code endDate} (both included) the fee is 0 for one biller. */
public record Promotion(UUID id, UUID billerId, LocalDate startDate, LocalDate endDate) {

    public Promotion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(billerId, "billerId");
        Objects.requireNonNull(startDate, "startDate");
        Objects.requireNonNull(endDate, "endDate");
        if (endDate.isBefore(startDate)) {
            throw new DomainException("INVALID_PROMOTION",
                    "end date " + endDate + " is before start date " + startDate);
        }
    }

    /** Creates a new promotion with a fresh id. */
    public static Promotion create(UUID billerId, LocalDate startDate, LocalDate endDate) {
        return new Promotion(UUID.randomUUID(), billerId, startDate, endDate);
    }

    /** True when a payment to {@code biller} on {@code date} is free. */
    public boolean appliesTo(UUID biller, LocalDate date) {
        return billerId.equals(biller) && !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}
