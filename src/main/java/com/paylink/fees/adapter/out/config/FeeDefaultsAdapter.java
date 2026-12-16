package com.paylink.fees.adapter.out.config;

import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.common.domain.Money;
import com.paylink.fees.adapter.out.config.FeeDefaultsProperties.FeeValues;
import com.paylink.fees.domain.FeeStrategy;
import com.paylink.fees.domain.FixedFee;
import com.paylink.fees.domain.PercentageFee;
import com.paylink.fees.domain.TieredFee;
import com.paylink.fees.port.out.FeeDefaults;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * {@link FeeDefaults} from application.yml. The values are checked once at startup, so a typo in the
 * configuration stops the application instead of producing wrong fees later.
 */
@Component
public class FeeDefaultsAdapter implements FeeDefaults {

    private final Map<BillerCategory, FeeStrategy> strategies = new EnumMap<>(BillerCategory.class);
    private final BigDecimal commissionPercent;

    public FeeDefaultsAdapter(FeeDefaultsProperties properties) {
        Map<String, FeeValues> fees = properties.fees() == null ? Map.of() : properties.fees();
        for (BillerCategory category : BillerCategory.values()) {
            String key = category.name().toLowerCase(Locale.ROOT);
            FeeValues values = fees.get(key);
            if (values != null) {
                strategies.put(category, toStrategy(key, values));
            }
        }
        if (properties.commission() == null || properties.commission().agentPercentOfFee() == null) {
            throw new IllegalStateException("paylink.commission.agent-percent-of-fee is not configured");
        }
        this.commissionPercent = properties.commission().agentPercentOfFee();
    }

    @Override
    public Optional<FeeStrategy> forCategory(BillerCategory category) {
        return Optional.ofNullable(strategies.get(category));
    }

    @Override
    public BigDecimal agentCommissionPercent() {
        return commissionPercent;
    }

    private static FeeStrategy toStrategy(String key, FeeValues values) {
        String type = values.type() == null ? "" : values.type().toUpperCase(Locale.ROOT);
        try {
            if ("FIXED".equals(type)) {
                return new FixedFee(Money.egp(values.amount()));
            }
            if ("PERCENTAGE".equals(type)) {
                return new PercentageFee(values.percent(), Money.egp(values.minimum()));
            }
            if ("TIERED".equals(type)) {
                return new TieredFee(Money.egp(values.threshold()), Money.egp(values.lowFee()),
                        Money.egp(values.highFee()));
            }
        } catch (RuntimeException ex) {
            throw new IllegalStateException("paylink.fees." + key + " is not valid: " + ex.getMessage(), ex);
        }
        throw new IllegalStateException("paylink.fees." + key + ".type must be FIXED, PERCENTAGE or TIERED, not '"
                + values.type() + "'");
    }
}
