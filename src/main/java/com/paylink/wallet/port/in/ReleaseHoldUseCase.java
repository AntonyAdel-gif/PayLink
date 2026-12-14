package com.paylink.wallet.port.in;

import com.paylink.wallet.port.in.dto.ReleaseHoldCommand;

/** FR-12: the payment failed; return the held money to the available balance. */
public interface ReleaseHoldUseCase {

    void release(ReleaseHoldCommand command);
}
