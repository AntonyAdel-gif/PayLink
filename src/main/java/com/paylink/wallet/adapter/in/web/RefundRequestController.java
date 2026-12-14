package com.paylink.wallet.adapter.in.web;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.wallet.port.in.DecideRefundUseCase;
import com.paylink.wallet.port.in.dto.RefundRequestView;

/**
 * FR-27: support approves or rejects a refund request. Customers ask for a refund through Payment Processing,
 * which checks the payment first and then calls Wallet's RequestRefundUseCase.
 */
@RestController
@RequestMapping("/api/v1/refund-requests/{refundRequestId}")
class RefundRequestController {

    private final DecideRefundUseCase decideRefund;

    RefundRequestController(DecideRefundUseCase decideRefund) {
        this.decideRefund = decideRefund;
    }

    @PostMapping("/approve")
    RefundRequestView approve(@PathVariable UUID refundRequestId, @RequestHeader(ActorHeader.NAME) UUID actorId) {
        return decideRefund.approve(refundRequestId, actorId);
    }

    @PostMapping("/reject")
    RefundRequestView reject(@PathVariable UUID refundRequestId, @RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody RejectRequest request) {
        return decideRefund.reject(refundRequestId, actorId, request.reason());
    }

    record RejectRequest(@NotBlank String reason) {
    }
}
