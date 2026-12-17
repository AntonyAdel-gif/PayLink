package com.paylink.payment.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import com.paylink.common.domain.Money;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.domain.StatusChange;
import com.paylink.payment.port.out.DuplicatePaymentException;
import com.paylink.payment.port.out.PaymentRepository;

/** Stores payments in {@code payment.payments} and their history in {@code payment.payment_status_history}. */
@Component
class PaymentPersistenceAdapter implements PaymentRepository {

    private static final List<PaymentStatus> DAILY_LIMIT_STATUSES = Arrays.stream(PaymentStatus.values())
            .filter(PaymentStatus::countsTowardDailyLimit).toList();

    private final PaymentJpaRepository payments;
    private final PaymentHistoryJpaRepository history;

    PaymentPersistenceAdapter(PaymentJpaRepository payments, PaymentHistoryJpaRepository history) {
        this.payments = payments;
        this.history = history;
    }

    @Override
    public void insert(Payment payment) {
        try {
            payments.saveAndFlush(PaymentEntity.from(payment));
        } catch (DataIntegrityViolationException ex) {
            // uq_payments_payer_key: the same payer and key were saved by a request running at the same time
            throw new DuplicatePaymentException(payment.getOrder().idempotencyKey(), ex);
        }
        appendNewHistory(payment, 0);
    }

    @Override
    public void save(Payment payment) {
        PaymentEntity entity = payments.findById(payment.getId())
                .orElseThrow(() -> new IllegalStateException("payment not saved yet: " + payment.getReference()));
        entity.copyState(payment);
        payments.save(entity);
        appendNewHistory(payment, (int) history.countByPaymentId(payment.getId()));
    }

    @Override
    public Optional<Payment> findByReference(String reference) {
        return payments.findByReference(reference).map(this::toDomain);
    }

    @Override
    public Optional<Payment> findByReferenceForUpdate(String reference) {
        return payments.findByReferenceForUpdate(reference).map(this::toDomain);
    }

    @Override
    public Optional<Payment> findByPayerAndIdempotencyKey(UUID payerUserId, String idempotencyKey) {
        return payments.findByPayerUserIdAndIdempotencyKey(payerUserId, idempotencyKey).map(this::toDomain);
    }

    @Override
    public Money sumDailyLimitAmountSince(UUID payerUserId, Instant since) {
        BigDecimal sum = payments.sumAmount(payerUserId, since, DAILY_LIMIT_STATUSES);
        return sum == null ? Money.ZERO : Money.egp(sum);
    }

    @Override
    public int countAttemptsSince(UUID payerUserId, Instant since) {
        return Math.toIntExact(payments.countByPayerUserIdAndCreatedAtGreaterThanEqual(payerUserId, since));
    }

    @Override
    public List<Payment> findDueForRequery(Instant now, int limit) {
        return payments.findDue(PaymentStatus.UNKNOWN, now, PageRequest.of(0, limit)).stream()
                .map(this::toDomain).toList();
    }

    private void appendNewHistory(Payment payment, int alreadySaved) {
        List<StatusChange> changes = payment.getHistory();
        for (int seq = alreadySaved; seq < changes.size(); seq++) {
            history.save(PaymentHistoryEntity.of(payment.getId(), seq + 1, changes.get(seq)));
        }
    }

    private Payment toDomain(PaymentEntity entity) {
        UUID id = entity.getId();
        List<StatusChange> changes = history.findByPaymentIdOrderBySeq(id).stream()
                .map(PaymentHistoryEntity::toDomain).toList();
        return entity.toDomain(changes);
    }
}
