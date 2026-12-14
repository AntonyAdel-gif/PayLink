package com.paylink.wallet.port.in.dto;

import java.util.UUID;

/** The payment failed: the held money returns to the available balance. */
public record ReleaseHoldCommand(UUID holdId, String paymentReference, String reason, UUID actorId) {
}
