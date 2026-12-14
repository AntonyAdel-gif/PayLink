package com.paylink.wallet.port.in;

import java.util.UUID;

import com.paylink.wallet.port.in.dto.AccountView;

/** FR-2: upgrade a customer to VERIFIED, which raises the daily limit. */
public interface UpgradeVerificationUseCase {

    AccountView upgradeToVerified(UUID customerId, UUID actorId);
}
