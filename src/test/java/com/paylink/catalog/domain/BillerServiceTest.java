package com.paylink.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** FR-6 / FR-7: a service has amount limits and the fields a customer must enter. */
class BillerServiceTest {

    private static final UUID ELECTROCO = UUID.randomUUID();
    private static final List<RequiredField> METER =
            List.of(new RequiredField("meterNumber", "Meter number", "STRING", true));

    @Test
    void aNewServiceIsActiveWithItsLimitsAndFields() {
        // US-6 AC1: "electricity" with minimum 5.00 and maximum 10,000.00 EGP
        BillerService service = BillerService.create(ELECTROCO, "Electricity bill", Money.egp("5.00"),
                Money.egp("10000.00"), METER);

        assertThat(service.isActive()).isTrue();
        assertThat(service.billerId()).isEqualTo(ELECTROCO);
        assertThat(service.minAmount()).isEqualTo(Money.egp("5.00"));
        assertThat(service.maxAmount()).isEqualTo(Money.egp("10000.00"));
        assertThat(service.requiredFields()).isEqualTo(METER);
    }

    @Test
    void rejectsAMinimumAboveTheMaximum() {
        assertThatThrownBy(() -> BillerService.create(ELECTROCO, "Electricity bill", Money.egp("100.00"),
                Money.egp("50.00"), METER))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_SERVICE");
    }

    @Test
    void rejectsAMinimumThatIsNotPositive() {
        assertThatThrownBy(() -> BillerService.create(ELECTROCO, "Electricity bill", Money.ZERO,
                Money.egp("50.00"), METER))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsTwoFieldsWithTheSameName() {
        List<RequiredField> twice = List.of(new RequiredField("meterNumber", "Meter number", "STRING", true),
                new RequiredField("meterNumber", "Meter again", "STRING", true));

        assertThatThrownBy(() -> BillerService.create(ELECTROCO, "Electricity bill", Money.egp("5.00"),
                Money.egp("10000.00"), twice))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("meterNumber");
    }

    @Test
    void rejectsAFieldWithABlankName() {
        assertThatThrownBy(() -> new RequiredField(" ", "Meter number", "STRING", true))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void updateReplacesNameLimitsAndFields() {
        BillerService service = BillerService.create(ELECTROCO, "Electricity bill", Money.egp("5.00"),
                Money.egp("10000.00"), METER);
        List<RequiredField> account = List.of(new RequiredField("accountNumber", "Account number", "STRING", true));

        service.update("Electricity", Money.egp("10.00"), Money.egp("5000.00"), account);

        assertThat(service.name()).isEqualTo("Electricity");
        assertThat(service.minAmount()).isEqualTo(Money.egp("10.00"));
        assertThat(service.maxAmount()).isEqualTo(Money.egp("5000.00"));
        assertThat(service.requiredFields()).isEqualTo(account);
    }

    @Test
    void canBeDisabled() {
        BillerService service = BillerService.create(ELECTROCO, "Electricity bill", Money.egp("5.00"),
                Money.egp("10000.00"), METER);

        service.deactivate();

        assertThat(service.isActive()).isFalse();
    }
}
