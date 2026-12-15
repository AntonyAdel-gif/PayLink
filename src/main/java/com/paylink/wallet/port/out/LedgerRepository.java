package com.paylink.wallet.port.out;

import java.util.List;
import java.util.UUID;

import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.LedgerEntryType;

/** The append-only ledger ({@code wallet.ledger_entries}). There is no update and no delete (FR-5). */
public interface LedgerRepository {

    void append(LedgerEntry entry);

    /** Sum of every entry of the wallet: its available balance. 0.00 for a wallet with no entries. */
    Money sumByWallet(UUID walletId);

    /** True when an entry of {@code type} already exists for the payment (guards against paying twice). */
    boolean existsByPaymentReferenceAndType(String paymentReference, LedgerEntryType type);

    /** Entries of the wallet, newest first. {@code page} starts at 0. */
    List<LedgerEntry> findByWallet(UUID walletId, int page, int size);
}
