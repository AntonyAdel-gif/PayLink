package com.paylink.wallet.port.in;

import java.util.UUID;

import com.paylink.wallet.port.in.dto.AccountView;

/** Read an account. Used by Payment (wallet, level, blocked) and Notifications (phone number). */
public interface GetAccountUseCase {

    /** @throws com.paylink.common.domain.NotFoundException if the user does not exist */
    AccountView getAccount(UUID userId);
}
