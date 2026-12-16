package com.paylink.catalog.adapter.out.persistence;

import com.paylink.catalog.domain.Biller;
import com.paylink.catalog.domain.Category;
import com.paylink.catalog.port.out.BillerRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** {@link BillerRepository} on SQL Server. */
@Component
public class BillerPersistenceAdapter implements BillerRepository {

    private final BillerJpaRepository repository;

    public BillerPersistenceAdapter(BillerJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Biller> findById(UUID id) {
        return repository.findById(id).map(BillerPersistenceAdapter::toDomain);
    }

    @Override
    public boolean existsByCode(String code) {
        return repository.existsByCode(code);
    }

    @Override
    public List<Biller> findAllActive() {
        return repository.findByActiveTrueOrderByName().stream().map(BillerPersistenceAdapter::toDomain).toList();
    }

    @Override
    public Biller save(Biller biller) {
        return toDomain(repository.save(new BillerEntity(biller.id(), biller.code(), biller.name(),
                biller.category().name(), biller.protocol(), biller.isActive())));
    }

    private static Biller toDomain(BillerEntity entity) {
        return new Biller(entity.getId(), entity.getCode(), entity.getName(), Category.valueOf(entity.getCategory()),
                entity.getProtocol(), entity.isActive());
    }
}
