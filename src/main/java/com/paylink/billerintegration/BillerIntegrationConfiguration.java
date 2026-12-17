package com.paylink.billerintegration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registers the biller settings. The adapters themselves are components in their own packages. */
@Configuration
@EnableConfigurationProperties(BillerIntegrationProperties.class)
class BillerIntegrationConfiguration {
}
