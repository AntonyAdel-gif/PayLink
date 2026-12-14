package com.paylink.wallet.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * FR-27: a customer asks for a refund of a completed payment. The caller (Payment Processing) has already
 * checked that the payment is Completed and belongs to this customer.
 */
public record RequestRefundCommand(
        UUID customerId,
        UUID walletId,
        String paymentReference,
        Money amount,
        String reason) {
}
