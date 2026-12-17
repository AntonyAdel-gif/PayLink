package com.paylink.payment.adapter.out.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registers {@link PaymentProperties} as the {@link com.paylink.payment.port.out.PaymentTimings} bean. */
@Configuration
@EnableConfigurationProperties(PaymentProperties.class)
class PaymentConfiguration {
}
