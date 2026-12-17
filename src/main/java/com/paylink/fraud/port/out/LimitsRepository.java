package com.paylink.fraud.port.out;

import java.util.Optional;

import com.paylink.fraud.domain.Limits;

/** Stores the limits an admin set (table fraud.limits, one row). Empty until an admin changes them. */
public interface LimitsRepository {

    Optional<Limits> find();

    /** Inserts the limits, or replaces the saved ones. */
    Limits save(Limits limits);
}
