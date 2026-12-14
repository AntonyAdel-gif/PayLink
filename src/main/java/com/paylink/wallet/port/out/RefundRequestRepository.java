package com.paylink.wallet.port.out;

import java.util.Optional;
import java.util.UUID;

import com.paylink.wallet.domain.RefundRequest;

/** Refund requests of the wallet schema ({@code wallet.refund_requests}). */
public interface RefundRequestRepository {

    Optional<RefundRequest> findById(UUID id);

    boolean existsByPaymentReference(String paymentReference);

    void save(RefundRequest request);
}
