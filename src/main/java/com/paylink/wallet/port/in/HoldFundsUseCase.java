package com.paylink.wallet.port.in;

import com.paylink.wallet.port.in.dto.HoldFundsCommand;
import com.paylink.wallet.port.in.dto.HoldResult;

/**
 * FR-12: hold money for a payment. Locks the wallet row, so two payments at the same moment cannot both
 * succeed and the balance never goes negative (hard case 4). Joins the caller's transaction.
 */
public interface HoldFundsUseCase {

    HoldResult hold(HoldFundsCommand command);
}
