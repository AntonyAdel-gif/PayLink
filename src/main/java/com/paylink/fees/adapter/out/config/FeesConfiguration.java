package com.paylink.fees.adapter.out.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registers {@link FeeDefaultsProperties}. */
@Configuration
@EnableConfigurationProperties(FeeDefaultsProperties.class)
public class FeesConfiguration {
}
