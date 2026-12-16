package com.paylink.fees.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.domain.DomainException;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** US-16 AC3: a promotion makes the fee 0 for one biller between two dates (inclusive). */
class PromotionTest {

    private static final UUID AQUACO = UUID.randomUUID();
    private static final UUID ELECTROCO = UUID.randomUUID();

    private final Promotion december = Promotion.create(AQUACO, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7));

    @Test
    void appliesToItsBillerInsideThePeriod() {
        assertThat(december.appliesTo(AQUACO, LocalDate.of(2026, 12, 3))).isTrue();
    }

    @Test
    void includesTheFirstAndLastDay() {
        assertThat(december.appliesTo(AQUACO, LocalDate.of(2026, 12, 1))).isTrue();
        assertThat(december.appliesTo(AQUACO, LocalDate.of(2026, 12, 7))).isTrue();
    }

    @Test
    void doesNotApplyOutsideThePeriod() {
        assertThat(december.appliesTo(AQUACO, LocalDate.of(2026, 11, 30))).isFalse();
        assertThat(december.appliesTo(AQUACO, LocalDate.of(2026, 12, 8))).isFalse();
    }

    @Test
    void doesNotApplyToOtherBillers() {
        assertThat(december.appliesTo(ELECTROCO, LocalDate.of(2026, 12, 3))).isFalse();
    }

    @Test
    void rejectsAnEndDateBeforeTheStartDate() {
        assertThatThrownBy(() -> Promotion.create(AQUACO, LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("end date");
    }

    @Test
    void createGivesEachPromotionItsOwnId() {
        Promotion other = Promotion.create(AQUACO, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7));
        assertThat(other.id()).isNotEqualTo(december.id());
    }
}
