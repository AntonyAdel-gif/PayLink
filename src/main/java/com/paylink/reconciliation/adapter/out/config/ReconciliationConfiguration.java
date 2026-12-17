package com.paylink.reconciliation.adapter.out.config;

import java.time.ZoneId;
import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import com.paylink.reconciliation.port.out.ReconciliationSettings;

/** Gives the Reconciliation core its settings from configuration. */
@Configuration
@EnableConfigurationProperties(ReconciliationProperties.class)
class ReconciliationConfiguration implements ReconciliationSettings {

    private final ReconciliationProperties properties;

    ReconciliationConfiguration(ReconciliationProperties properties) {
        this.properties = properties;
    }

    @Override
    public ZoneId zone() {
        return properties.zone();
    }

    @Override
    public List<String> billers() {
        return properties.billers();
    }
}
