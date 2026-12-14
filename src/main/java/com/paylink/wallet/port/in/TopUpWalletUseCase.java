package com.paylink.wallet.port.in;

import com.paylink.wallet.port.in.dto.BalanceView;
import com.paylink.wallet.port.in.dto.TopUpCommand;

/** FR-4: add money to a wallet (simulated card or agent cash). */
public interface TopUpWalletUseCase {

    BalanceView topUp(TopUpCommand command);
}
