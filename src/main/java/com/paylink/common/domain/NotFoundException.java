package com.paylink.common.domain;

import java.util.Locale;

/** A requested entity (payment, wallet, biller, ...) does not exist. Mapped to HTTP 404. */
public class NotFoundException extends DomainException {

    public NotFoundException(String entity, Object id) {
        super(entity.toUpperCase(Locale.ROOT) + "_NOT_FOUND", entity + " not found: " + id);
    }
}
