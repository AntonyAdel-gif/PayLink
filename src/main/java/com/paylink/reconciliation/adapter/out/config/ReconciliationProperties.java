package com.paylink.reconciliation.adapter.out.config;

import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code paylink.reconciliation}: where settlement files are, which billers send them, and the local day.
 *
 * @param settlementDir folder the billers' files are put in, named {@code <biller>-<yyyy-MM-dd>.csv}
 * @param zone          the zone that decides which day a payment belongs to (the billers cut files by it)
 * @param billers       billers the nightly run reconciles
 * @param nightlyCron   when the nightly run starts (in {@code zone}); it reconciles the day before
 */
@ConfigurationProperties(prefix = "paylink.reconciliation")
public record ReconciliationProperties(
        Path settlementDir,
        ZoneId zone,
        List<String> billers,
        String nightlyCron) {

    public ReconciliationProperties {
        settlementDir = settlementDir == null ? Path.of("settlement-files") : settlementDir;
        zone = zone == null ? ZoneId.of("Africa/Cairo") : zone;
        billers = billers == null ? List.of() : List.copyOf(billers);
        nightlyCron = nightlyCron == null ? "0 30 2 * * *" : nightlyCron;
    }
}
