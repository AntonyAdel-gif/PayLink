package com.paylink.wallet.port.in;

import com.paylink.wallet.port.in.dto.RefundRequestView;
import com.paylink.wallet.port.in.dto.RequestRefundCommand;

/** FR-27: record a refund request for support to decide. */
public interface RequestRefundUseCase {

    RefundRequestView request(RequestRefundCommand command);
}
