package com.paylink.wallet.port.in;

import com.paylink.wallet.port.in.dto.CaptureHoldCommand;

/** The biller confirmed: turn the hold into the final charge and credit the fee income. */
public interface CaptureHoldUseCase {

    void capture(CaptureHoldCommand command);
}
