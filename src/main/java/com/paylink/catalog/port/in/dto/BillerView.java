package com.paylink.catalog.port.in.dto;

import java.util.UUID;

/** A biller. {@code code} (e.g. ELECTROCO) selects the biller adapter in Biller Integration. */
public record BillerView(
        UUID id,
        String code,
        String name,
        BillerCategory category,
        String protocol,
        boolean active) {
}
