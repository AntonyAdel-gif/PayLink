package com.paylink.wallet.port.in;

import java.util.UUID;

import com.paylink.wallet.port.in.dto.RefundRequestView;

/** FR-27: support approves (a REFUND ledger entry is written) or rejects a refund request. */
public interface DecideRefundUseCase {

    RefundRequestView approve(UUID refundRequestId, UUID supportId);

    RefundRequestView reject(UUID refundRequestId, UUID supportId, String reason);
}
