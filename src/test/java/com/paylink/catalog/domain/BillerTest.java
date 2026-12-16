package com.paylink.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.common.domain.DomainException;
import org.junit.jupiter.api.Test;

/** FR-6: billers are added active, can be edited and disabled; the code never changes. */
class BillerTest {

    @Test
    void aNewBillerIsActiveWithAnUpperCaseCode() {
        Biller biller = Biller.create(" electroco ", "ElectroCo", Category.ELECTRICITY, "REST_JSON");

        assertThat(biller.isActive()).isTrue();
        assertThat(biller.code()).isEqualTo("ELECTROCO");
        assertThat(biller.id()).isNotNull();
    }

    @Test
    void rejectsACodeWithSpacesOrSymbols() {
        assertThatThrownBy(() -> Biller.create("electro co!", "ElectroCo", Category.ELECTRICITY, "REST_JSON"))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_BILLER");
    }

    @Test
    void rejectsABlankName() {
        assertThatThrownBy(() -> Biller.create("ELECTROCO", " ", Category.ELECTRICITY, "REST_JSON"))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void canBeDisabledAndEnabledAgain() {
        Biller biller = Biller.create("AQUACO", "AquaCo", Category.WATER, "SOAP_XML");

        biller.deactivate();
        assertThat(biller.isActive()).isFalse();

        biller.activate();
        assertThat(biller.isActive()).isTrue();
    }

    @Test
    void updateChangesNameAndProtocolButNotTheCode() {
        Biller biller = Biller.create("ELECTROCO", "ElectroCo", Category.ELECTRICITY, "REST_JSON");

        biller.update("ElectroCo Egypt", "REST_JSON_V2");

        assertThat(biller.name()).isEqualTo("ElectroCo Egypt");
        assertThat(biller.protocol()).isEqualTo("REST_JSON_V2");
        assertThat(biller.code()).isEqualTo("ELECTROCO");
    }
}
