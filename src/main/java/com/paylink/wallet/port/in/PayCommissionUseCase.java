package com.paylink.wallet.port.in;

import com.paylink.wallet.port.in.dto.PayCommissionCommand;

/** FR-17: credit the agent's commission when an agent payment completes. */
public interface PayCommissionUseCase {

    void payCommission(PayCommissionCommand command);
}
