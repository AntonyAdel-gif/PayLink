package com.paylink.fees.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** FR-16: the fee of a payment is its service's strategy, or 0 during a promotion of its biller. */
class FeeCalculatorTest {

    private static final UUID AQUACO = UUID.randomUUID();
    private static final FeeStrategy WATER = new FixedFee(Money.egp("2.50"));
    private static final List<Promotion> PROMOTIONS =
            List.of(Promotion.create(AQUACO, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7)));

    private final FeeCalculator calculator = new FeeCalculator();

    @Test
    void usesTheStrategyWhenNoPromotionApplies() {
        Money fee = calculator.calculate(WATER, Money.egp("120.00"), AQUACO, LocalDate.of(2026, 12, 8), PROMOTIONS);
        assertThat(fee).isEqualTo(Money.egp("2.50"));
    }

    @Test
    void isZeroDuringAPromotionOfTheBiller() {
        Money fee = calculator.calculate(WATER, Money.egp("120.00"), AQUACO, LocalDate.of(2026, 12, 3), PROMOTIONS);
        assertThat(fee).isEqualTo(Money.ZERO);
    }

    @Test
    void usesTheStrategyWhenThereAreNoPromotions() {
        Money fee = calculator.calculate(WATER, Money.egp("120.00"), AQUACO, LocalDate.of(2026, 12, 3), List.of());
        assertThat(fee).isEqualTo(Money.egp("2.50"));
    }

    @Test
    void rejectsAnAmountThatIsNotPositive() {
        assertThatThrownBy(() -> calculator.calculate(WATER, Money.ZERO, AQUACO, LocalDate.of(2026, 12, 8), List.of()))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("greater than 0");
    }
}
