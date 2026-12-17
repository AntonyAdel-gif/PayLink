package com.paylink.payment.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.paylink.common.domain.Money;
import com.paylink.payment.domain.Payment;

/** Stores payments and their history (table payment.payments). */
public interface PaymentRepository {

    /**
     * Saves a new payment.
     *
     * @throws DuplicatePaymentException if the payer already used this idempotency key (hard case 1)
     */
    void insert(Payment payment);

    /** Saves the changes of an existing payment, including new history entries. */
    void save(Payment payment);

    Optional<Payment> findByReference(String reference);

    /** Loads a payment and locks its row until the transaction ends, so two answers cannot both apply. */
    Optional<Payment> findByReferenceForUpdate(String reference);

    Optional<Payment> findByPayerAndIdempotencyKey(UUID payerUserId, String idempotencyKey);

    /** Sum of the amounts (without fee) of the payer's payments created since {@code since} that count. */
    Money sumDailyLimitAmountSince(UUID payerUserId, Instant since);

    /** Number of payment attempts (any state) the payer started since {@code since} (velocity rule). */
    int countAttemptsSince(UUID payerUserId, Instant since);

    /** Payments in Unknown whose next re-query time is not after {@code now}, oldest first. */
    List<Payment> findDueForRequery(Instant now, int limit);
}
