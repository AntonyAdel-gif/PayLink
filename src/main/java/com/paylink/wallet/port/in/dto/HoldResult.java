package com.paylink.wallet.port.in.dto;

import java.util.UUID;

import com.paylink.common.domain.Money;

/**
 * Result of a hold. When {@code placed} is false the payment must be Rejected with {@code rejectionReason};
 * no money moved. Insufficient funds is a normal business outcome, so it is a result, not an exception.
 */
public record HoldResult(boolean placed, UUID holdId, Money availableAfter, String rejectionReason) {

    public static HoldResult placed(UUID holdId, Money availableAfter) {
        return new HoldResult(true, holdId, availableAfter, null);
    }

    public static HoldResult insufficientFunds(Money available) {
        return new HoldResult(false, null, available, "Insufficient funds: available balance is " + available);
    }
}
