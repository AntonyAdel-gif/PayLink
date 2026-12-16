package com.paylink.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import com.paylink.catalog.domain.Biller;
import com.paylink.catalog.domain.BillerService;
import com.paylink.catalog.port.in.dto.BillerCategory;
import com.paylink.catalog.port.in.dto.BillerView;
import com.paylink.catalog.port.in.dto.CreateBillerCommand;
import com.paylink.catalog.port.in.dto.CreateServiceCommand;
import com.paylink.catalog.port.in.dto.RequiredFieldView;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.catalog.port.in.dto.UpdateBillerCommand;
import com.paylink.catalog.port.in.dto.UpdateServiceCommand;
import com.paylink.catalog.port.out.BillerRepository;
import com.paylink.catalog.port.out.BillerServiceRepository;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Use cases of the Biller Catalog (FR-6, FR-7), tested with in-memory fakes instead of a database. */
class BillerCatalogServiceTest {

    private static final UUID ADMIN = UUID.randomUUID();
    private static final List<RequiredFieldView> METER =
            List.of(new RequiredFieldView("meterNumber", "Meter number", "STRING", true));
    private static final List<RequiredFieldView> PHONE =
            List.of(new RequiredFieldView("phoneNumber", "Phone number", "PHONE", true));

    private final InMemoryBillers billers = new InMemoryBillers();
    private final InMemoryServices services = new InMemoryServices();
    private final RecordingAudit audit = new RecordingAudit();
    private final BillerCatalogService catalog =
            new BillerCatalogService(billers, services, new CatalogAuditTrail(audit));

    @Test
    void anAddedBillerAndServiceAppearInTheCatalogAsActive() {
        // US-6 AC1
        BillerView electroCo = addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY);
        ServiceView electricity = addService(electroCo.id(), "electricity", METER);

        assertThat(catalog.listActiveBillers()).containsExactly(electroCo);
        assertThat(catalog.listActiveServices(electroCo.id())).containsExactly(electricity);
        assertThat(electricity.active()).isTrue();
        assertThat(electricity.billerCode()).isEqualTo("ELECTROCO");
        assertThat(electricity.category()).isEqualTo(BillerCategory.ELECTRICITY);
        assertThat(electricity.minAmount()).isEqualTo(Money.egp("5.00"));
        assertThat(electricity.maxAmount()).isEqualTo(Money.egp("10000.00"));
    }

    @Test
    void onlyActiveBillersAreListed() {
        // US-7 AC1: 3 active billers and 1 disabled biller -> 3 shown
        BillerView electroCo = addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY);
        BillerView aquaCo = addBiller("AQUACO", "AquaCo", BillerCategory.WATER);
        BillerView topUpNet = addBiller("TOPUPNET", "TopUpNet", BillerCategory.MOBILE);
        BillerView netCo = addBiller("NETCO", "NetCo", BillerCategory.INTERNET);

        catalog.setBillerActive(netCo.id(), false, ADMIN);

        assertThat(catalog.listActiveBillers()).extracting(BillerView::code)
                .containsExactlyInAnyOrder(electroCo.code(), aquaCo.code(), topUpNet.code());
    }

    @Test
    void eachServiceShowsTheFieldsTheCustomerMustEnter() {
        // US-7 AC2: ElectroCo asks for the meter number, TopUpNet for the phone number
        UUID electroCo = addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY).id();
        UUID topUpNet = addBiller("TOPUPNET", "TopUpNet", BillerCategory.MOBILE).id();
        addService(electroCo, "electricity", METER);
        addService(topUpNet, "mobile top-up", PHONE);

        assertThat(catalog.listActiveServices(electroCo).getFirst().requiredFields()).isEqualTo(METER);
        assertThat(catalog.listActiveServices(topUpNet).getFirst().requiredFields()).isEqualTo(PHONE);
    }

    @Test
    void aDisabledBillerMakesItsServicesInactiveForNewPayments() {
        // US-6 AC2: Payment reads ServiceView.active() before starting a payment
        UUID electroCo = addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY).id();
        ServiceView electricity = addService(electroCo, "electricity", METER);

        catalog.setBillerActive(electroCo, false, ADMIN);

        assertThat(catalog.getService(electricity.id()).active()).isFalse();
        assertThat(catalog.listActiveServices(electroCo)).isEmpty();
    }

    @Test
    void aDisabledServiceIsNotListed() {
        UUID electroCo = addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY).id();
        ServiceView electricity = addService(electroCo, "electricity", METER);

        catalog.setServiceActive(electricity.id(), false, ADMIN);

        assertThat(catalog.listActiveServices(electroCo)).isEmpty();
        assertThat(catalog.getService(electricity.id()).active()).isFalse();
    }

    @Test
    void rejectsASecondBillerWithTheSameCode() {
        addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY);

        assertThatThrownBy(() -> addBiller("electroco", "Another", BillerCategory.ELECTRICITY))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("BILLER_CODE_TAKEN");
    }

    @Test
    void getServiceFailsForAnUnknownService() {
        assertThatThrownBy(() -> catalog.getService(UUID.randomUUID())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void addingAServiceToAnUnknownBillerFails() {
        assertThatThrownBy(() -> addService(UUID.randomUUID(), "electricity", METER))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void updatesABiller() {
        BillerView electroCo = addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY);

        BillerView updated = catalog.updateBiller(electroCo.id(),
                new UpdateBillerCommand("ElectroCo Egypt", "REST_JSON_V2", ADMIN));

        assertThat(updated.name()).isEqualTo("ElectroCo Egypt");
        assertThat(updated.protocol()).isEqualTo("REST_JSON_V2");
        assertThat(updated.code()).isEqualTo("ELECTROCO");
    }

    @Test
    void updatesAService() {
        UUID electroCo = addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY).id();
        ServiceView electricity = addService(electroCo, "electricity", METER);

        ServiceView updated = catalog.updateService(electricity.id(), new UpdateServiceCommand("Electricity",
                Money.egp("10.00"), Money.egp("5000.00"), METER, ADMIN));

        assertThat(updated.maxAmount()).isEqualTo(Money.egp("5000.00"));
        assertThat(catalog.getService(electricity.id())).isEqualTo(updated);
    }

    @Test
    void everyChangeIsAuditedWithTheAdmin() {
        // US-26 AC2: an admin disables a biller -> the admin, the time (added by Audit) and the change
        UUID electroCo = addBiller("ELECTROCO", "ElectroCo", BillerCategory.ELECTRICITY).id();
        ServiceView electricity = addService(electroCo, "electricity", METER);
        catalog.setBillerActive(electroCo, false, ADMIN);
        catalog.setServiceActive(electricity.id(), false, ADMIN);

        assertThat(audit.records).extracting(RecordAuditCommand::action).containsExactly(
                AuditAction.BILLER_CHANGED, AuditAction.SERVICE_CHANGED,
                AuditAction.BILLER_CHANGED, AuditAction.SERVICE_CHANGED);
        assertThat(audit.records).extracting(RecordAuditCommand::entityType)
                .containsExactly("BILLER", "SERVICE", "BILLER", "SERVICE");
        assertThat(audit.records).allSatisfy(record -> assertThat(record.actorId()).isEqualTo(ADMIN));
        assertThat(audit.records.get(2).reason()).contains("disabled");
    }

    private BillerView addBiller(String code, String name, BillerCategory category) {
        return catalog.createBiller(new CreateBillerCommand(code, name, category, "REST_JSON", ADMIN));
    }

    private ServiceView addService(UUID billerId, String name, List<RequiredFieldView> fields) {
        return catalog.createService(new CreateServiceCommand(billerId, name, Money.egp("5.00"),
                Money.egp("10000.00"), fields, ADMIN));
    }

    private static final class InMemoryBillers implements BillerRepository {
        private final Map<UUID, Biller> billers = new LinkedHashMap<>();

        @Override
        public Optional<Biller> findById(UUID id) {
            return Optional.ofNullable(billers.get(id));
        }

        @Override
        public boolean existsByCode(String code) {
            return billers.values().stream().anyMatch(biller -> biller.code().equals(code));
        }

        @Override
        public List<Biller> findAllActive() {
            return billers.values().stream().filter(Biller::isActive).toList();
        }

        @Override
        public Biller save(Biller biller) {
            billers.put(biller.id(), biller);
            return biller;
        }
    }

    private static final class InMemoryServices implements BillerServiceRepository {
        private final Map<UUID, BillerService> services = new LinkedHashMap<>();

        @Override
        public Optional<BillerService> findById(UUID id) {
            return Optional.ofNullable(services.get(id));
        }

        @Override
        public List<BillerService> findActiveByBillerId(UUID billerId) {
            return services.values().stream()
                    .filter(service -> service.billerId().equals(billerId) && service.isActive())
                    .toList();
        }

        @Override
        public BillerService save(BillerService service) {
            services.put(service.id(), service);
            return service;
        }
    }

    private static final class RecordingAudit implements RecordAuditUseCase {
        private final List<RecordAuditCommand> records = new ArrayList<>();

        @Override
        public void record(RecordAuditCommand command) {
            records.add(command);
        }
    }
}
