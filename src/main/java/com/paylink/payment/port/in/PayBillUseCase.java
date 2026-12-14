package com.paylink.payment.port.in;

import com.paylink.payment.port.in.dto.PayBillCommand;
import com.paylink.payment.port.in.dto.PaymentResult;

/**
 * FR-9 to FR-13: pay a bill from the wallet, following the life cycle of brief section 2.5.
 * Sending the same {@code idempotencyKey} again returns the first result and charges nothing (FR-10).
 */
public interface PayBillUseCase {

    PaymentResult pay(PayBillCommand command, String idempotencyKey);
}
