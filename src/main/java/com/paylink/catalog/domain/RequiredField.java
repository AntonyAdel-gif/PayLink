package com.paylink.catalog.domain;

import com.paylink.common.domain.DomainException;
import java.util.regex.Pattern;

/**
 * An input the customer must give for a service (FR-7), e.g. name "meterNumber", label "Meter number".
 * {@code name} is the key the biller adapter reads; {@code label} is what the customer sees.
 */
public record RequiredField(String name, String label, String dataType, boolean required) {

    private static final Pattern NAME = Pattern.compile("[a-zA-Z][a-zA-Z0-9]{0,49}");

    public RequiredField {
        name = CatalogRules.requireText(name, "field name", BillerService.INVALID_SERVICE);
        if (!NAME.matcher(name).matches()) {
            throw new DomainException(BillerService.INVALID_SERVICE,
                    "field name must be letters and digits, starting with a letter: " + name);
        }
        label = CatalogRules.requireText(label, "field label", BillerService.INVALID_SERVICE);
        dataType = CatalogRules.requireText(dataType, "field data type", BillerService.INVALID_SERVICE);
    }
}
