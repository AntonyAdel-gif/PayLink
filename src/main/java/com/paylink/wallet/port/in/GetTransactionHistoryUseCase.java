package com.paylink.wallet.port.in;

import java.util.List;
import java.util.UUID;

import com.paylink.wallet.port.in.dto.LedgerEntryView;

/** FR-3: ledger entries of a wallet, newest first. {@code page} starts at 0. */
public interface GetTransactionHistoryUseCase {

    List<LedgerEntryView> getHistory(UUID walletId, int page, int size);
}
