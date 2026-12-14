package com.paylink.wallet.port.out;

import java.util.Optional;
import java.util.UUID;

import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.Hold;

/** Holds of the wallet schema ({@code wallet.holds}). */
public interface HoldRepository {

    Optional<Hold> findById(UUID id);

    /** Reads the hold and locks its row until the transaction ends, so a capture and a release cannot both win. */
    Optional<Hold> findByIdForUpdate(UUID id);

    Optional<Hold> findByPaymentReference(String paymentReference);

    /** Sum of the wallet's ACTIVE holds: its held balance. 0.00 when there are none. */
    Money sumActiveByWallet(UUID walletId);

    void save(Hold hold);
}
