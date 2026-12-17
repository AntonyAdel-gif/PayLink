package com.paylink.reconciliation.adapter.in.scheduler;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.paylink.reconciliation.adapter.out.config.ReconciliationProperties;
import com.paylink.reconciliation.port.in.RunNightlyReconciliationUseCase;

/**
 * Brief step 9: every night, compare yesterday's settlement files with PayLink's payments
 * ({@code paylink.reconciliation.nightly-cron}, default 02:30 Cairo time).
 */
@Component
class NightlyReconciliationJob {

    private static final Logger LOG = LoggerFactory.getLogger(NightlyReconciliationJob.class);

    private final RunNightlyReconciliationUseCase reconciliation;
    private final ZoneId zone;
    private final Clock clock;

    NightlyReconciliationJob(RunNightlyReconciliationUseCase reconciliation, ReconciliationProperties properties,
            Clock clock) {
        this.reconciliation = reconciliation;
        this.zone = properties.zone();
        this.clock = clock;
    }

    @Scheduled(cron = "${paylink.reconciliation.nightly-cron:0 30 2 * * *}",
            zone = "${paylink.reconciliation.zone:Africa/Cairo}")
    void reconcileYesterday() {
        LocalDate yesterday = LocalDate.now(clock.withZone(zone)).minusDays(1);
        int reports = reconciliation.runAll(yesterday).size();
        LOG.info("Nightly reconciliation for {}: {} report(s)", yesterday, reports);
    }
}
