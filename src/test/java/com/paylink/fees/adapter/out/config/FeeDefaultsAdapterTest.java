package com.paylink.fees.adapter.out.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.common.domain.Money;
import com.paylink.fees.adapter.out.config.FeeDefaultsProperties.Commission;
import com.paylink.fees.adapter.out.config.FeeDefaultsProperties.FeeValues;
import com.paylink.fees.domain.FixedFee;
import com.paylink.fees.domain.PercentageFee;
import com.paylink.fees.domain.TieredFee;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The paylink.fees block of application.yml becomes one fee strategy per category. */
class FeeDefaultsAdapterTest {

    private static final FeeDefaultsProperties SECTION_TWO_SIX = new FeeDefaultsProperties(
            Map.of(
                    "electricity", new FeeValues("FIXED", new BigDecimal("2.50"), null, null, null, null, null),
                    "water", new FeeValues("FIXED", new BigDecimal("2.50"), null, null, null, null, null),
                    "mobile", new FeeValues("PERCENTAGE", null, new BigDecimal("1.5"), new BigDecimal("1.00"),
                            null, null, null),
                    "internet", new FeeValues("TIERED", null, null, null, new BigDecimal("200.00"),
                            new BigDecimal("2.00"), new BigDecimal("4.00"))),
            new Commission(new BigDecimal("40")));

    private final FeeDefaultsAdapter defaults = new FeeDefaultsAdapter(SECTION_TWO_SIX);

    @Test
    void mapsEachCategoryToItsStrategy() {
        assertThat(defaults.forCategory(BillerCategory.ELECTRICITY)).contains(new FixedFee(Money.egp("2.50")));
        assertThat(defaults.forCategory(BillerCategory.WATER)).contains(new FixedFee(Money.egp("2.50")));
        assertThat(defaults.forCategory(BillerCategory.MOBILE))
                .contains(new PercentageFee(new BigDecimal("1.5"), Money.egp("1.00")));
        assertThat(defaults.forCategory(BillerCategory.INTERNET))
                .contains(new TieredFee(Money.egp("200.00"), Money.egp("2.00"), Money.egp("4.00")));
    }

    @Test
    void returnsTheCommissionPercent() {
        assertThat(defaults.agentCommissionPercent()).isEqualByComparingTo("40");
    }

    @Test
    void aCategoryWithoutConfigurationHasNoDefault() {
        FeeDefaultsAdapter onlyWater = new FeeDefaultsAdapter(new FeeDefaultsProperties(
                Map.of("water", new FeeValues("FIXED", new BigDecimal("2.50"), null, null, null, null, null)),
                new Commission(new BigDecimal("40"))));

        assertThat(onlyWater.forCategory(BillerCategory.MOBILE)).isEmpty();
    }

    @Test
    void failsAtStartupForAnUnknownFeeType() {
        FeeDefaultsProperties broken = new FeeDefaultsProperties(
                Map.of("water", new FeeValues("BANANA", new BigDecimal("2.50"), null, null, null, null, null)),
                new Commission(new BigDecimal("40")));

        assertThatThrownBy(() -> new FeeDefaultsAdapter(broken))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("paylink.fees.water");
    }

    @Test
    void failsAtStartupWhenTheCommissionIsMissing() {
        assertThatThrownBy(() -> new FeeDefaultsAdapter(new FeeDefaultsProperties(Map.of(), null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("paylink.commission");
    }
}
