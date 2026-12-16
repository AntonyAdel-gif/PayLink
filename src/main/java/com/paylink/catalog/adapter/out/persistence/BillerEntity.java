package com.paylink.catalog.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Nationalized;

/** A row of catalog.billers. */
@Entity
@Table(schema = "catalog", name = "billers")
public class BillerEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 30, unique = true)
    private String code;

    @Nationalized
    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 20)
    private String category;

    @Column(nullable = false, length = 50)
    private String protocol;

    @Column(nullable = false)
    private boolean active;

    protected BillerEntity() {
    }

    BillerEntity(UUID id, String code, String name, String category, String protocol, boolean active) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.category = category;
        this.protocol = protocol;
        this.active = active;
    }

    UUID getId() {
        return id;
    }

    String getCode() {
        return code;
    }

    String getName() {
        return name;
    }

    String getCategory() {
        return category;
    }

    String getProtocol() {
        return protocol;
    }

    boolean isActive() {
        return active;
    }
}
