package com.paylink.catalog.port.out;

import com.paylink.catalog.domain.BillerService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Stores services and their required fields (tables catalog.services and catalog.required_fields). */
public interface BillerServiceRepository {

    Optional<BillerService> findById(UUID id);

    List<BillerService> findActiveByBillerId(UUID billerId);

    BillerService save(BillerService service);
}
