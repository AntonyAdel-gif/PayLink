package com.paylink.payment.port.in;

import com.paylink.payment.port.in.dto.BillerCallbackCommand;
import com.paylink.payment.port.in.dto.CallbackResult;

/** FR-14: apply an asynchronous biller answer. Duplicates are ignored and logged (hard case 6). */
public interface HandleBillerCallbackUseCase {

    CallbackResult handle(BillerCallbackCommand command);
}
