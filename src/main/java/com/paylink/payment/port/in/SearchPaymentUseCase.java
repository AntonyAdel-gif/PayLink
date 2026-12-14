package com.paylink.payment.port.in;

import java.util.Optional;

import com.paylink.payment.port.in.dto.PaymentDetailsView;

/** FR-20: support searches a payment by reference and sees its full history. */
public interface SearchPaymentUseCase {

    Optional<PaymentDetailsView> findByReference(String reference);
}
