package com.paylink.wallet.port.in;

import java.util.UUID;

import com.paylink.wallet.port.in.dto.BalanceView;

/** FR-3: available and held balance, computed from the ledger. */
public interface GetWalletBalanceUseCase {

    BalanceView getBalance(UUID walletId);
}
