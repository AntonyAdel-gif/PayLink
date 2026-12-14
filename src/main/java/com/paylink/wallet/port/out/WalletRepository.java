package com.paylink.wallet.port.out;

import java.util.Optional;
import java.util.UUID;

import com.paylink.wallet.domain.Wallet;

/** Wallets of the wallet schema ({@code wallet.wallets}). */
public interface WalletRepository {

    Optional<Wallet> findById(UUID id);

    /**
     * Reads the wallet and locks its row until the transaction ends. Every operation that can lower the available
     * balance takes this lock first, so two payments on one wallet run one after the other and the balance never
     * goes negative (hard case 4).
     */
    Optional<Wallet> findByIdForUpdate(UUID id);

    Optional<Wallet> findByOwner(UUID ownerUserId);

    /** PayLink's fee-income wallet (owner type SYSTEM). There is exactly one; V3 creates it. */
    Wallet getSystemWallet();

    void save(Wallet wallet);
}
