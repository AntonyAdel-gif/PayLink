package com.paylink.reconciliation.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.common.events.PaymentCompletedEvent;
import com.paylink.common.events.PaymentFailedEvent;
import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.common.events.PaymentRefundedEvent;
import com.paylink.common.events.PaymentRejectedEvent;
import com.paylink.common.events.PaymentUnknownEvent;
import com.paylink.reconciliation.domain.OutcomeStatus;
import com.paylink.reconciliation.domain.PaymentOutcome;
import com.paylink.reconciliation.port.in.RecordPaymentOutcomeUseCase;
import com.paylink.reconciliation.port.out.PaymentOutcomeRepository;
import com.paylink.reconciliation.port.out.ProcessedEventRepository;
import com.paylink.reconciliation.port.out.ReconciliationSettings;

/**
 * Keeps Reconciliation's copy of payment outcomes up to date from payment events (ADR-0003: it never reads the
 * payment schema). A repeated event changes nothing; an event that arrives late never moves a status backwards.
 */
@Service
public class PaymentOutcomeService implements RecordPaymentOutcomeUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(PaymentOutcomeService.class);

    private final PaymentOutcomeRepository outcomes;
    private final ProcessedEventRepository processedEvents;
    private final ReconciliationSettings settings;
    private final Clock clock;

    public PaymentOutcomeService(PaymentOutcomeRepository outcomes, ProcessedEventRepository processedEvents,
            ReconciliationSettings settings, Clock clock) {
        this.outcomes = outcomes;
        this.processedEvents = processedEvents;
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void record(PaymentIntegrationEvent event) {
        Optional<OutcomeStatus> status = statusOf(event);
        if (status.isEmpty()) {
            return;
        }
        if (!processedEvents.markProcessed(event.eventId(), clock.instant())) {
            LOG.info("Payment event {} for {} already recorded; ignored", event.eventId(), event.paymentReference());
            return;
        }
        Optional<PaymentOutcome> existing = outcomes.findByReference(event.paymentReference());
        if (existing.isEmpty()) {
            LocalDate day = event.occurredAt().atZone(settings.zone()).toLocalDate();
            outcomes.save(new PaymentOutcome(event.paymentReference(), event.billerCode(), event.amount(),
                    status.get(), day));
            return;
        }
        PaymentOutcome updated = existing.get().advanceTo(status.get());
        if (updated != existing.get()) {
            outcomes.save(updated);
        }
    }

    private static Optional<OutcomeStatus> statusOf(PaymentIntegrationEvent event) {
        return switch (event) {
            case PaymentCompletedEvent e -> Optional.of(OutcomeStatus.COMPLETED);
            case PaymentFailedEvent e -> Optional.of(OutcomeStatus.FAILED);
            case PaymentRefundedEvent e -> Optional.of(OutcomeStatus.REFUNDED);
            case PaymentUnknownEvent e -> Optional.of(OutcomeStatus.UNKNOWN);
            case PaymentRejectedEvent e -> Optional.empty();
        };
    }
}
