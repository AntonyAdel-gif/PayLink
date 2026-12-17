package com.paylink.notifications.application;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.notifications.domain.Notification;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationTemplate;
import com.paylink.notifications.domain.PaymentMessage;
import com.paylink.notifications.port.in.HandlePaymentEventUseCase;
import com.paylink.notifications.port.in.RetryFailedNotificationsUseCase;
import com.paylink.notifications.port.out.NotificationRepository;
import com.paylink.notifications.port.out.NotificationSender;
import com.paylink.notifications.port.out.NotificationTemplateRepository;
import com.paylink.notifications.port.out.ProcessedEventRepository;
import com.paylink.wallet.port.in.GetAccountUseCase;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * The Notifications use cases (FR-22, FR-23).
 *
 * <p>A payment event becomes one message per template of its outcome: the SMS goes to the payer's phone, the
 * push message to the payer's user id. Each message is tried once at once; a failure is only recorded, and the
 * retry job tries again until {@code paylink.notifications.max-attempts} (3) is reached, then the message is
 * UNDELIVERED (hard case 5). The event id is stored in the same transaction, so a repeated event sends nothing.
 */
@Service
public class NotificationService implements HandlePaymentEventUseCase, RetryFailedNotificationsUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationService.class);
    private static final int RETRY_BATCH = 100;

    private final NotificationRepository notifications;
    private final NotificationTemplateRepository templates;
    private final ProcessedEventRepository processedEvents;
    private final Map<NotificationChannel, NotificationSender> senders = new EnumMap<>(NotificationChannel.class);
    private final GetAccountUseCase accounts;
    private final Clock clock;
    private final int maxAttempts;

    NotificationService(NotificationRepository notifications, NotificationTemplateRepository templates,
            ProcessedEventRepository processedEvents, List<NotificationSender> senders, GetAccountUseCase accounts,
            Clock clock, @Value("${paylink.notifications.max-attempts:3}") int maxAttempts) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("paylink.notifications.max-attempts must be at least 1");
        }
        this.notifications = notifications;
        this.templates = templates;
        this.processedEvents = processedEvents;
        for (NotificationSender sender : senders) {
            this.senders.put(sender.channel(), sender);
        }
        this.accounts = accounts;
        this.clock = clock;
        this.maxAttempts = maxAttempts;
    }

    @Override
    @Transactional
    public void handle(PaymentIntegrationEvent event) {
        Objects.requireNonNull(event, "event");
        Instant now = clock.instant();
        if (!processedEvents.markProcessed(event.eventId(), now)) {
            LOG.info("Event {} for payment {} was already handled; ignored", event.eventId(),
                    event.paymentReference());
            return;
        }
        PaymentMessage message = PaymentMessage.of(event);
        List<NotificationTemplate> forOutcome = templates.findByCode(message.templateCode());
        if (forOutcome.isEmpty()) {
            return;
        }
        AccountView payer = accounts.getAccount(event.payerUserId());
        for (NotificationTemplate template : forOutcome) {
            String recipient = template.channel() == NotificationChannel.SMS
                    ? payer.phoneNumber() : payer.userId().toString();
            Notification notification = Notification.create(payer.userId(), event.paymentReference(), template,
                    recipient, template.render(message.values()), now);
            attempt(notification, now);
            notifications.save(notification);
        }
    }

    @Override
    @Transactional
    public int retryDue() {
        List<Notification> pending = notifications.findPending(RETRY_BATCH);
        Instant now = clock.instant();
        for (Notification notification : pending) {
            attempt(notification, now);
            notifications.save(notification);
        }
        return pending.size();
    }

    private void attempt(Notification notification, Instant now) {
        NotificationSender sender = senders.get(notification.getChannel());
        try {
            if (sender == null) {
                throw new IllegalStateException("no sender for channel " + notification.getChannel());
            }
            sender.send(notification.getRecipient(), notification.getBody());
            notification.recordSent(now);
        } catch (RuntimeException ex) {
            notification.recordFailure(ex.getMessage(), now, maxAttempts);
            LOG.warn("{} for payment {} failed (attempt {} of {}): {}", notification.getChannel(),
                    notification.getPaymentReference(), notification.getAttempts(), maxAttempts, ex.getMessage());
        }
    }
}
