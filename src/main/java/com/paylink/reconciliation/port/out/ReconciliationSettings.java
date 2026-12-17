package com.paylink.reconciliation.port.out;

import java.time.ZoneId;
import java.util.List;

/** Reconciliation settings from configuration ({@code paylink.reconciliation}). */
public interface ReconciliationSettings {

    /** The zone that decides which day a payment belongs to; the billers cut their files by it. */
    ZoneId zone();

    /** Billers whose settlement files the nightly run reads. */
    List<String> billers();
}
