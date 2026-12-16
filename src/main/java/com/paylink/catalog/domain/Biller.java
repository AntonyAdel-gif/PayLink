package com.paylink.catalog.domain;

import com.paylink.common.domain.DomainException;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * A company that issues bills (FR-6). Its {@code code}, e.g. ELECTROCO, selects the biller adapter in
 * Biller Integration and never changes. A disabled biller accepts no new payments.
 */
public class Biller {

    static final String INVALID_BILLER = "INVALID_BILLER";
    private static final Pattern CODE = Pattern.compile("[A-Z0-9_]{2,30}");

    private final UUID id;
    private final String code;
    private final Category category;
    private String name;
    private String protocol;
    private boolean active;

    public Biller(UUID id, String code, String name, Category category, String protocol, boolean active) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = normaliseCode(code);
        this.category = Objects.requireNonNull(category, "category");
        this.name = CatalogRules.requireText(name, "name", INVALID_BILLER);
        this.protocol = CatalogRules.requireText(protocol, "protocol", INVALID_BILLER);
        this.active = active;
    }

    /** A new, active biller. */
    public static Biller create(String code, String name, Category category, String protocol) {
        return new Biller(UUID.randomUUID(), code, name, category, protocol, true);
    }

    /** Changes the name and protocol; the code stays the same. */
    public void update(String newName, String newProtocol) {
        this.name = CatalogRules.requireText(newName, "name", INVALID_BILLER);
        this.protocol = CatalogRules.requireText(newProtocol, "protocol", INVALID_BILLER);
    }

    public void activate() {
        active = true;
    }

    /** New payments are refused; payments already in progress are not affected (US-6 AC2). */
    public void deactivate() {
        active = false;
    }

    public UUID id() {
        return id;
    }

    public String code() {
        return code;
    }

    public String name() {
        return name;
    }

    public Category category() {
        return category;
    }

    public String protocol() {
        return protocol;
    }

    public boolean isActive() {
        return active;
    }

    private static String normaliseCode(String code) {
        String value = CatalogRules.requireText(code, "code", INVALID_BILLER).toUpperCase(Locale.ROOT);
        if (!CODE.matcher(value).matches()) {
            throw new DomainException(INVALID_BILLER,
                    "code must be 2 to 30 letters, digits or underscores: " + code);
        }
        return value;
    }
}
