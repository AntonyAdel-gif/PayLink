package com.paylink.payment.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/** FR-8: amount, fee and total shown before paying (e.g. 350.00 + 2.50 = 352.50). */
public record QuoteView(
        UUID serviceId,
        String billerCode,
        String accountRef,
        String customerName,
        Money amount,
        Money fee,
        Money total) {
}
