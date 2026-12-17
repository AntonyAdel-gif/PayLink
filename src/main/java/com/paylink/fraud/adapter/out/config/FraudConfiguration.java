package com.paylink.fraud.adapter.out.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registers {@link LimitDefaultsProperties}. */
@Configuration
@EnableConfigurationProperties(LimitDefaultsProperties.class)
public class FraudConfiguration {
}
