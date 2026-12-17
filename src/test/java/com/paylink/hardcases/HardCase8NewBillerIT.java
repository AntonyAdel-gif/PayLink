package com.paylink.hardcases;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import com.paylink.billerintegration.BillerAdapterFactory;
import com.paylink.catalog.port.in.ManageBillersUseCase;
import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.catalog.port.in.dto.BillerView;
import com.paylink.catalog.port.in.dto.CreateBillerCommand;
import com.paylink.catalog.port.in.dto.CreateServiceCommand;
import com.paylink.catalog.port.in.dto.RequiredFieldView;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;
import com.paylink.wallet.port.in.dto.AccountView;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * Hard case 8 (Modifiability NFR): a new biller is added with only a new integration and configuration.
 *
 * <ul>
 *   <li>New integration: {@link NileNetAdapter}, one new {@link BillerGateway} class. The existing
 *       {@link BillerAdapterFactory} finds it by its code with no change.</li>
 *   <li>Configuration: an admin adds the biller and its service through the catalog API (FR-6), at run time.</li>
 *   <li>Existing modules unchanged: a customer pays the new biller through the same Payment code, and no module
 *       outside Biller Integration knows any concrete biller.</li>
 * </ul>
 */
class HardCase8NewBillerIT extends HardCaseTestBase {

    @Autowired
    ManageBillersUseCase catalogAdmin;

    @Autowired
    BillerAdapterFactory realBillers;

    @Test
    void aNewBillerIsPaidThroughTheExistingModulesAfterAddingOnlyAnAdapterAndConfiguration() {
        AccountView admin = customerWith("5.00");
        BillerView nileNet = catalogAdmin.createBiller(new CreateBillerCommand(NileNetAdapter.CODE, "NileNet",
                BillerCategory.INTERNET, "REST_JSON", admin.userId()));
        ServiceView internet = catalogAdmin.createService(new CreateServiceCommand(nileNet.id(), "Home internet",
                Money.egp("5.00"), Money.egp("10000.00"),
                List.of(new RequiredFieldView("subscriberId", "Subscriber ID", "STRING", true)), admin.userId()));
        BILLER.forward = realBillers.forBiller("nilenet");
        AccountView customer = customerWith("1000.00");

        PaymentResult paid = pay(customer, internet.id(), Map.of("subscriberId", "NN-42"), "150.00", "HC8-1");

        assertThat(paid.status()).isEqualTo("COMPLETED");
        assertThat(paid.fee()).isEqualTo(Money.egp("2.00"));   // the existing internet fee rule (tiered)
        assertThat(available(customer)).isEqualTo(Money.egp("848.00"));
        assertThat(NileNetAdapter.lastAccount).isEqualTo("NN-42");
    }

    @Test
    void noModuleOutsideBillerIntegrationKnowsAConcreteBiller() {
        JavaClasses production = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.paylink");

        noClasses().that().resideOutsideOfPackage("com.paylink.billerintegration..")
                .should().dependOnClassesThat().resideInAPackage("com.paylink.billerintegration..")
                .check(production);
    }

    /** Adds the new biller's adapter, as a new class in Biller Integration would. */
    @TestConfiguration
    static class NewBillerIntegration {

        @Bean
        BillerGateway nileNetAdapter() {
            return new NileNetAdapter();
        }
    }

    /** The whole new integration: protocol details would live here, hidden from every other module. */
    static final class NileNetAdapter implements BillerGateway {

        static final String CODE = "NILENET";
        static volatile String lastAccount;

        @Override
        public String billerCode() {
            return CODE;
        }

        @Override
        public BillInfo inquire(BillInquiryRequest request) {
            return new BillInfo(request.fields().get("subscriberId"), "NileNet customer", Money.egp("150.00"),
                    "NN-BILL-1");
        }

        @Override
        public BillerResult pay(BillerPaymentRequest request) {
            lastAccount = request.accountRef();
            return BillerResult.paid("NN-" + request.paymentReference());
        }

        @Override
        public BillerResult queryStatus(String paymentReference) {
            return BillerResult.paid("NN-" + paymentReference);
        }
    }
}
