package com.paylink.catalog.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.Nationalized;

/** A row of catalog.required_fields (one input field of a service). */
@Embeddable
public class RequiredFieldEmbeddable {

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Nationalized
    @Column(name = "label", nullable = false, length = 100)
    private String label;

    @Column(name = "data_type", nullable = false, length = 20)
    private String dataType;

    @Column(name = "is_required", nullable = false)
    private boolean required;

    protected RequiredFieldEmbeddable() {
    }

    RequiredFieldEmbeddable(String name, String label, String dataType, boolean required) {
        this.name = name;
        this.label = label;
        this.dataType = dataType;
        this.required = required;
    }

    String getName() {
        return name;
    }

    String getLabel() {
        return label;
    }

    String getDataType() {
        return dataType;
    }

    boolean isRequired() {
        return required;
    }
}
