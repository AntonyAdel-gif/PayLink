package com.paylink.wallet.port.in;

import com.paylink.wallet.port.in.dto.AccountView;
import com.paylink.wallet.port.in.dto.RegisterCustomerCommand;

/** FR-1: register a customer with a BASIC verification level and a wallet. */
public interface RegisterCustomerUseCase {

    AccountView register(RegisterCustomerCommand command);
}
