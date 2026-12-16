package com.paylink.catalog.domain;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * A service a biller offers, e.g. ElectroCo's electricity bill (FR-6, FR-7): its amount limits and the
 * fields the customer must enter. A disabled service accepts no new payments.
 */
public class BillerService {

    static final String INVALID_SERVICE = "INVALID_SERVICE";

    private final UUID id;
    private final UUID billerId;
    private String name;
    private Money minAmount;
    private Money maxAmount;
    private List<RequiredField> requiredFields;
    private boolean active;

    public BillerService(UUID id, UUID billerId, String name, Money minAmount, Money maxAmount,
            List<RequiredField> requiredFields, boolean active) {
        this.id = Objects.requireNonNull(id, "id");
        this.billerId = Objects.requireNonNull(billerId, "billerId");
        this.active = active;
        update(name, minAmount, maxAmount, requiredFields);
    }

    /** A new, active service. */
    public static BillerService create(UUID billerId, String name, Money minAmount, Money maxAmount,
            List<RequiredField> requiredFields) {
        return new BillerService(UUID.randomUUID(), billerId, name, minAmount, maxAmount, requiredFields, true);
    }

    /** Replaces the name, the limits and the required fields. */
    public final void update(String newName, Money newMin, Money newMax, List<RequiredField> newFields) {
        Objects.requireNonNull(newMin, "minAmount");
        Objects.requireNonNull(newMax, "maxAmount");
        if (newMin.isNegative() || newMin.isZero()) {
            throw new DomainException(INVALID_SERVICE, "minimum amount must be greater than 0: " + newMin);
        }
        if (newMin.isGreaterThan(newMax)) {
            throw new DomainException(INVALID_SERVICE,
                    "minimum amount " + newMin + " is above the maximum amount " + newMax);
        }
        List<RequiredField> fields = newFields == null ? List.of() : List.copyOf(newFields);
        Set<String> names = new HashSet<>();
        for (RequiredField field : fields) {
            if (!names.add(field.name())) {
                throw new DomainException(INVALID_SERVICE, "field " + field.name() + " is listed twice");
            }
        }
        this.name = CatalogRules.requireText(newName, "name", INVALID_SERVICE);
        this.minAmount = newMin;
        this.maxAmount = newMax;
        this.requiredFields = fields;
    }

    public void activate() {
        active = true;
    }

    public void deactivate() {
        active = false;
    }

    public UUID id() {
        return id;
    }

    public UUID billerId() {
        return billerId;
    }

    public String name() {
        return name;
    }

    public Money minAmount() {
        return minAmount;
    }

    public Money maxAmount() {
        return maxAmount;
    }

    public List<RequiredField> requiredFields() {
        return requiredFields;
    }

    public boolean isActive() {
        return active;
    }
}
