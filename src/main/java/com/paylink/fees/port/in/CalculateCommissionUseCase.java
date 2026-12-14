package com.paylink.fees.port.in;

import com.paylink.common.domain.Money;

/** FR-17: the agent commission, a configured percentage (40 %) of the service fee. */
public interface CalculateCommissionUseCase {

    Money calculateCommission(Money fee);
}
