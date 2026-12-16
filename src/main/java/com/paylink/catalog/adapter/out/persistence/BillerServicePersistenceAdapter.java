package com.paylink.catalog.adapter.out.persistence;

import com.paylink.catalog.domain.BillerService;
import com.paylink.catalog.domain.RequiredField;
import com.paylink.catalog.port.out.BillerServiceRepository;
import com.paylink.common.domain.Money;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** {@link BillerServiceRepository} on SQL Server. */
@Component
public class BillerServicePersistenceAdapter implements BillerServiceRepository {

    private final CatalogServiceJpaRepository repository;

    public BillerServicePersistenceAdapter(CatalogServiceJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<BillerService> findById(UUID id) {
        return repository.findById(id).map(BillerServicePersistenceAdapter::toDomain);
    }

    @Override
    public List<BillerService> findActiveByBillerId(UUID billerId) {
        return repository.findByBillerIdAndActiveTrueOrderByName(billerId).stream()
                .map(BillerServicePersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public BillerService save(BillerService service) {
        List<RequiredFieldEmbeddable> fields = service.requiredFields().stream()
                .map(field -> new RequiredFieldEmbeddable(field.name(), field.label(), field.dataType(),
                        field.required()))
                .toList();
        return toDomain(repository.save(new CatalogServiceEntity(service.id(), service.billerId(), service.name(),
                service.minAmount().amount(), service.maxAmount().amount(), service.isActive(), fields)));
    }

    private static BillerService toDomain(CatalogServiceEntity entity) {
        List<RequiredField> fields = entity.getRequiredFields().stream()
                .map(field -> new RequiredField(field.getName(), field.getLabel(), field.getDataType(),
                        field.isRequired()))
                .toList();
        return new BillerService(entity.getId(), entity.getBillerId(), entity.getName(),
                Money.egp(entity.getMinAmount()), Money.egp(entity.getMaxAmount()), fields, entity.isActive());
    }
}
