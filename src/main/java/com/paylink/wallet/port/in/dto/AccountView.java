package com.paylink.wallet.port.in.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Public view of a user account. {@code walletId} is null for admins and support employees.
 * {@code blockedUntil} is null when the account is not blocked.
 */
public record AccountView(
        UUID userId,
        String name,
        String phoneNumber,
        UserRole role,
        boolean verified,
        boolean blocked,
        Instant blockedUntil,
        UUID walletId) {
}
