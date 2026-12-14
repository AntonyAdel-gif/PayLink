package com.paylink.fees.port.in;

import com.paylink.common.domain.Money;
import com.paylink.fees.port.in.dto.FeeQuery;

/** FR-16: the service fee for a payment, including the promotion period. */
public interface CalculateFeeUseCase {

    Money calculateFee(FeeQuery query);
}
