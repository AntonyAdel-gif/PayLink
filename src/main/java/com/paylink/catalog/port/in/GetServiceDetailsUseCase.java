package com.paylink.catalog.port.in;

import java.util.UUID;

import com.paylink.catalog.port.in.dto.ServiceView;

/** Used by Payment Processing before an inquiry or payment (limits, active flag, biller code). */
public interface GetServiceDetailsUseCase {

    /** @throws com.paylink.common.domain.NotFoundException if the service does not exist */
    ServiceView getService(UUID serviceId);
}
