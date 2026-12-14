package com.paylink.wallet.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * The biller confirmed: the hold becomes the final charge and {@code fee} is credited to PayLink's
 * fee-income (SYSTEM) wallet, in the caller's transaction.
 */
public record CaptureHoldCommand(UUID holdId, String paymentReference, Money fee, UUID actorId) {
}
