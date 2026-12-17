package com.paylink.payment.application;

import java.util.Map;

import com.paylink.catalog.port.in.dto.RequiredFieldView;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.common.domain.DomainException;

/** Checks the customer's inputs against the service's required fields (FR-7) and finds the account reference. */
final class BillerInput {

    private BillerInput() {
    }

    /**
     * @return the value of the service's first required field (e.g. the meter number), used as the account
     *         reference at the biller
     * @throws DomainException MISSING_FIELD if a required field is missing or blank
     */
    static String accountRef(ServiceView service, Map<String, String> fields) {
        String accountRef = null;
        for (RequiredFieldView field : service.requiredFields()) {
            String value = fields.get(field.name());
            boolean blank = value == null || value.isBlank();
            if (field.required() && blank) {
                throw new DomainException("MISSING_FIELD", field.label() + " is required");
            }
            if (accountRef == null && !blank) {
                accountRef = value.strip();
            }
        }
        if (accountRef == null) {
            accountRef = fields.values().stream().filter(v -> v != null && !v.isBlank()).findFirst()
                    .map(String::strip)
                    .orElseThrow(() -> new DomainException("MISSING_FIELD", "The account number is required"));
        }
        return accountRef;
    }

    /** New payments and inquiries are refused for a disabled service (US-6). */
    static void requireActive(ServiceView service) {
        if (!service.active()) {
            throw new DomainException("SERVICE_INACTIVE",
                    "The service " + service.name() + " is not available at the moment");
        }
    }
}
