package com.paylink.catalog.application;

import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.catalog.domain.Biller;
import com.paylink.catalog.domain.BillerService;
import com.paylink.catalog.domain.Category;
import com.paylink.catalog.domain.RequiredField;
import com.paylink.catalog.port.in.GetServiceDetailsUseCase;
import com.paylink.catalog.port.in.ListBillersUseCase;
import com.paylink.catalog.port.in.ManageBillersUseCase;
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
import com.paylink.common.domain.NotFoundException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The Biller Catalog use cases (FR-6, FR-7). Every change is audited.
 *
 * <p>A service counts as active only when both it and its biller are active, so disabling a biller stops
 * new payments to all of its services (US-6 AC2).
 */
@Service
public class BillerCatalogService implements ListBillersUseCase, GetServiceDetailsUseCase, ManageBillersUseCase {

    private final BillerRepository billers;
    private final BillerServiceRepository services;
    private final CatalogAuditTrail audit;

    BillerCatalogService(BillerRepository billers, BillerServiceRepository services, CatalogAuditTrail audit) {
        this.billers = billers;
        this.services = services;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillerView> listActiveBillers() {
        return billers.findAllActive().stream().map(BillerCatalogService::toView).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceView> listActiveServices(UUID billerId) {
        Biller biller = requireBiller(billerId);
        if (!biller.isActive()) {
            return List.of();
        }
        return services.findActiveByBillerId(billerId).stream().map(service -> toView(service, biller)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceView getService(UUID serviceId) {
        BillerService service = requireService(serviceId);
        return toView(service, requireBiller(service.billerId()));
    }

    @Override
    @Transactional
    public BillerView createBiller(CreateBillerCommand command) {
        Objects.requireNonNull(command, "command");
        Biller biller = Biller.create(command.code(), command.name(), toDomain(command.category()),
                command.protocol());
        if (billers.existsByCode(biller.code())) {
            throw new DomainException("BILLER_CODE_TAKEN", "a biller with code " + biller.code() + " exists");
        }
        billers.save(biller);
        auditBiller(command.actorId(), biller, "created " + biller.code() + " (" + biller.name() + ")");
        return toView(biller);
    }

    @Override
    @Transactional
    public BillerView updateBiller(UUID billerId, UpdateBillerCommand command) {
        Objects.requireNonNull(command, "command");
        Biller biller = requireBiller(billerId);
        String old = biller.name() + ", " + biller.protocol();
        biller.update(command.name(), command.protocol());
        billers.save(biller);
        auditBiller(command.actorId(), biller,
                "updated from " + old + " to " + biller.name() + ", " + biller.protocol());
        return toView(biller);
    }

    @Override
    @Transactional
    public BillerView setBillerActive(UUID billerId, boolean active, UUID actorId) {
        Biller biller = requireBiller(billerId);
        if (active) {
            biller.activate();
        } else {
            biller.deactivate();
        }
        billers.save(biller);
        auditBiller(actorId, biller, active ? "enabled" : "disabled");
        return toView(biller);
    }

    @Override
    @Transactional
    public ServiceView createService(CreateServiceCommand command) {
        Objects.requireNonNull(command, "command");
        Biller biller = requireBiller(command.billerId());
        BillerService service = BillerService.create(biller.id(), command.name(), command.minAmount(),
                command.maxAmount(), toDomain(command.requiredFields()));
        services.save(service);
        auditService(command.actorId(), service,
                "created " + service.name() + " for " + biller.code() + ", limits " + limits(service));
        return toView(service, biller);
    }

    @Override
    @Transactional
    public ServiceView updateService(UUID serviceId, UpdateServiceCommand command) {
        Objects.requireNonNull(command, "command");
        BillerService service = requireService(serviceId);
        String old = service.name() + ", limits " + limits(service);
        service.update(command.name(), command.minAmount(), command.maxAmount(),
                toDomain(command.requiredFields()));
        services.save(service);
        auditService(command.actorId(), service,
                "updated from " + old + " to " + service.name() + ", limits " + limits(service));
        return toView(service, requireBiller(service.billerId()));
    }

    @Override
    @Transactional
    public ServiceView setServiceActive(UUID serviceId, boolean active, UUID actorId) {
        BillerService service = requireService(serviceId);
        if (active) {
            service.activate();
        } else {
            service.deactivate();
        }
        services.save(service);
        auditService(actorId, service, active ? "enabled" : "disabled");
        return toView(service, requireBiller(service.billerId()));
    }

    private Biller requireBiller(UUID billerId) {
        return billers.findById(billerId).orElseThrow(() -> new NotFoundException("Biller", billerId));
    }

    private BillerService requireService(UUID serviceId) {
        return services.findById(serviceId).orElseThrow(() -> new NotFoundException("Service", serviceId));
    }

    private void auditBiller(UUID actorId, Biller biller, String reason) {
        audit.record(actorId, AuditAction.BILLER_CHANGED, CatalogAuditTrail.ENTITY_BILLER, biller.id(), reason);
    }

    private void auditService(UUID actorId, BillerService service, String reason) {
        audit.record(actorId, AuditAction.SERVICE_CHANGED, CatalogAuditTrail.ENTITY_SERVICE, service.id(), reason);
    }

    private static String limits(BillerService service) {
        return service.minAmount() + " to " + service.maxAmount();
    }

    private static BillerView toView(Biller biller) {
        return new BillerView(biller.id(), biller.code(), biller.name(), toView(biller.category()),
                biller.protocol(), biller.isActive());
    }

    private static ServiceView toView(BillerService service, Biller biller) {
        List<RequiredFieldView> fields = service.requiredFields().stream()
                .map(field -> new RequiredFieldView(field.name(), field.label(), field.dataType(), field.required()))
                .toList();
        return new ServiceView(service.id(), biller.id(), biller.code(), service.name(), toView(biller.category()),
                service.minAmount(), service.maxAmount(), service.isActive() && biller.isActive(), fields);
    }

    private static BillerCategory toView(Category category) {
        return BillerCategory.valueOf(category.name());
    }

    private static Category toDomain(BillerCategory category) {
        Objects.requireNonNull(category, "category");
        return Category.valueOf(category.name());
    }

    private static List<RequiredField> toDomain(List<RequiredFieldView> fields) {
        return fields.stream()
                .map(field -> new RequiredField(field.name(), field.label(), field.dataType(), field.required()))
                .toList();
    }
}
