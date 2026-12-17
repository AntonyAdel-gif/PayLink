package com.paylink.payment.application;

import java.time.Clock;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.paylink.common.domain.DomainException;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.port.in.RequeryUnknownPaymentsUseCase;
import com.paylink.payment.port.out.PaymentRepository;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerGatewayProvider;
import com.paylink.payment.port.out.biller.BillerResult;

/**
 * FR-13 (hard case 2): asks the biller again about payments in Unknown, 1, 5 and 15 minutes after they became
 * Unknown. A confirmation completes the payment, a refusal fails and refunds it, and no answer schedules the
 * next re-query. After the last one the payment waits for reconciliation; it is never refunded automatically.
 *
 * <p>Each biller call happens outside a transaction; each answer is applied in its own transaction, so one
 * slow or broken biller does not stop the others.
 */
@Service
public class RequeryService implements RequeryUnknownPaymentsUseCase {

    static final int BATCH_SIZE = 50;

    private static final Logger LOG = LoggerFactory.getLogger(RequeryService.class);

    private final PaymentRepository payments;
    private final BillerGatewayProvider billers;
    private final PaymentCompletionService completion;
    private final Clock clock;

    public RequeryService(PaymentRepository payments, BillerGatewayProvider billers,
            PaymentCompletionService completion, Clock clock) {
        this.payments = payments;
        this.billers = billers;
        this.completion = completion;
        this.clock = clock;
    }

    @Override
    public int requeryDuePayments() {
        List<Payment> due = payments.findDueForRequery(clock.instant(), BATCH_SIZE);
        int requeried = 0;
        for (Payment payment : due) {
            try {
                BillerGateway gateway = billers.forBiller(payment.getOrder().billerCode());
                BillerResult answer = BillerCalls.queryStatus(gateway, payment.getReference());
                completion.applyRequeryAnswer(payment.getReference(), answer);
                requeried++;
            } catch (DomainException ex) {
                LOG.warn("Re-query of payment {} failed: {}", payment.getReference(), ex.getMessage());
            }
        }
        return requeried;
    }
}
