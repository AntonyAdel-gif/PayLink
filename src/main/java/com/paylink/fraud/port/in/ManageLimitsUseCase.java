package com.paylink.fraud.port.in;

import com.paylink.fraud.port.in.dto.LimitsView;
import com.paylink.fraud.port.in.dto.UpdateLimitsCommand;

/** FR-24: read and change the limits. Every change is audited. */
public interface ManageLimitsUseCase {

    LimitsView getLimits();

    LimitsView updateLimits(UpdateLimitsCommand command);
}
