package com.paylink.payment.port.in.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.paylink.common.domain.Money;

/** FR-20: a payment with its full history, for support. */
public record PaymentDetailsView(
        String reference,
        String status,
        UUID payerUserId,
        UUID serviceId,
        String billerCode,
        String accountRef,
        Money amount,
        Money fee,
        Money total,
        Instant createdAt,
        Instant updatedAt,
        List<PaymentHistoryView> history) {

    public PaymentDetailsView {
        history = List.copyOf(history);
    }
}
