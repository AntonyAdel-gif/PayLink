package com.paylink.payment.adapter.out.persistence;

import java.time.Instant;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.paylink.payment.port.out.BillerCallbackLog;

/**
 * Records processed callbacks in {@code payment.biller_callbacks}. Callers lock the payment row first, so two
 * copies of one callback are handled one after the other and the second finds the first's row.
 */
@Component
class BillerCallbackLogAdapter implements BillerCallbackLog {

    private final BillerCallbackJpaRepository callbacks;

    BillerCallbackLogAdapter(BillerCallbackJpaRepository callbacks) {
        this.callbacks = callbacks;
    }

    @Override
    public boolean recordIfNew(String billerCode, String callbackId, String paymentReference, Instant receivedAt) {
        BillerCallbackEntity.Key key = new BillerCallbackEntity.Key(billerCode.toUpperCase(Locale.ROOT), callbackId);
        if (callbacks.existsById(key)) {
            return false;
        }
        callbacks.save(new BillerCallbackEntity(key, paymentReference, receivedAt));
        return true;
    }
}
