package com.paylink.catalog.port.in;

import java.util.List;
import java.util.UUID;

import com.paylink.catalog.port.in.dto.BillerView;
import com.paylink.catalog.port.in.dto.ServiceView;

/** FR-7: what a customer can pay. Only active billers and services are listed. */
public interface ListBillersUseCase {

    List<BillerView> listActiveBillers();

    List<ServiceView> listActiveServices(UUID billerId);
}
