package com.paylink.payment.adapter.out.persistence;

import java.io.Serializable;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.hibernate.annotations.Immutable;
import org.springframework.data.domain.Persistable;

/** Row of {@code payment.biller_callbacks}: one per processed callback, so a duplicate is recognised. */
@Entity
@Immutable
@Table(schema = "payment", name = "biller_callbacks")
class BillerCallbackEntity implements Persistable<BillerCallbackEntity.Key> {

    @EmbeddedId
    private Key id;

    @Column(name = "payment_reference", nullable = false, length = 40)
    private String paymentReference;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected BillerCallbackEntity() {
        // for JPA
    }

    BillerCallbackEntity(Key id, String paymentReference, Instant receivedAt) {
        this.id = id;
        this.paymentReference = paymentReference;
        this.receivedAt = receivedAt;
    }

    @Override
    public Key getId() {
        return id;
    }

    @Override
    @Transient
    public boolean isNew() {
        return true;
    }

    /** Biller code plus the biller's own callback id. */
    @Embeddable
    record Key(@Column(name = "biller_code", length = 40) String billerCode,
            @Column(name = "callback_id", length = 100) String callbackId) implements Serializable {
    }
}
