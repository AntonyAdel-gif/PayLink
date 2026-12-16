package com.paylink.fees.adapter.out.config;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The {@code paylink.fees} and {@code paylink.commission} blocks of application.yml.
 * Keys of {@code fees} are category names in lower case (electricity, water, mobile, internet).
 */
@ConfigurationProperties(prefix = "paylink")
public record FeeDefaultsProperties(Map<String, FeeValues> fees, Commission commission) {

    /** One category's values; only the fields of its {@code type} are set. */
    public record FeeValues(String type, BigDecimal amount, BigDecimal percent, BigDecimal minimum,
            BigDecimal threshold, BigDecimal lowFee, BigDecimal highFee) {
    }

    /** The agent commission as a percentage of the fee. */
    public record Commission(BigDecimal agentPercentOfFee) {
    }
}
