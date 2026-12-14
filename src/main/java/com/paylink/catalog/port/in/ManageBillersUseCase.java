package com.paylink.catalog.port.in;

import java.util.UUID;

import com.paylink.catalog.port.in.dto.BillerView;
import com.paylink.catalog.port.in.dto.CreateBillerCommand;
import com.paylink.catalog.port.in.dto.CreateServiceCommand;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.catalog.port.in.dto.UpdateBillerCommand;
import com.paylink.catalog.port.in.dto.UpdateServiceCommand;

/** FR-6: admin adds, edits and disables billers and services. Every change is audited. */
public interface ManageBillersUseCase {

    BillerView createBiller(CreateBillerCommand command);

    BillerView updateBiller(UUID billerId, UpdateBillerCommand command);

    BillerView setBillerActive(UUID billerId, boolean active, UUID actorId);

    ServiceView createService(CreateServiceCommand command);

    ServiceView updateService(UUID serviceId, UpdateServiceCommand command);

    ServiceView setServiceActive(UUID serviceId, boolean active, UUID actorId);
}
