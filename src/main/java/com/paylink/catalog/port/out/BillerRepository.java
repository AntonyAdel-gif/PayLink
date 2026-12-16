package com.paylink.catalog.port.out;

import com.paylink.catalog.domain.Biller;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Stores billers (table catalog.billers). */
public interface BillerRepository {

    Optional<Biller> findById(UUID id);

    boolean existsByCode(String code);

    List<Biller> findAllActive();

    Biller save(Biller biller);
}
