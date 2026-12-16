package com.paylink.catalog.domain;

import com.paylink.common.domain.DomainException;

/** Shared checks for catalog values. */
final class CatalogRules {

    private CatalogRules() {
    }

    static String requireText(String value, String field, String code) {
        if (value == null || value.isBlank()) {
            throw new DomainException(code, field + " must not be blank");
        }
        return value.strip();
    }
}
