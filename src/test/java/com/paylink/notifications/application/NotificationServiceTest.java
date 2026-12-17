package com.paylink.notifications.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;
import com.paylink.common.events.PaymentCompletedEvent;
import com.paylink.common.events.PaymentFailedEvent;
import com.paylink.common.events.PaymentRejectedEvent;
import com.paylink.notifications.domain.Notification;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.domain.NotificationStatus;
import com.paylink.notifications.domain.NotificationTemplate;
import com.paylink.notifications.domain.PaymentMessage;
import com.paylink.notifications.port.out.NotificationRepository;
import com.paylink.notifications.port.out.NotificationSender;
import com.paylink.notifications.port.out.NotificationTemplateRepository;
import com.paylink.notifications.port.out.ProcessedEventRepository;
import com.paylink.wallet.port.in.dto.AccountView;
import com.paylink.wallet.port.in.dto.UserRole;

/** Use cases of the Notifications module (FR-22, FR-23, hard case 5), tested with in-memory fakes. */
class NotificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final UUID SARA = UUID.randomUUID();
    private static final String SARA_PHONE = "01012345678";
    private static final Money AMOUNT = Money.egp("350.00");

    private final InMemoryNotifications saved = new InMemoryNotifications();
    private final FakeSender sms = new FakeSender(NotificationChannel.SMS);
    private final FakeSender push = new FakeSender(NotificationChannel.PUSH);
    private final InMemoryProcessedEvents processed = new InMemoryProcessedEvents();

    private final NotificationService service = new NotificationService(saved, new Templates(), processed,
            List.of(sms, push), id -> new AccountView(id, "Sara", SARA_PHONE, UserRole.CUSTOMER, false, false, null,
                    UUID.randomUUID()), Clock.fixed(NOW, ZoneOffset.UTC), 3);

    @Test
    void aCompletedPaymentSendsAnSmsAndAPushWithTheAmountAndReference() {
        service.handle(completed("PL-1"));

        assertThat(sms.sent).containsExactly(SARA_PHONE + ": Payment PL-1 of 350.00 EGP to ELECTROCO is complete.");
        assertThat(push.sent).containsExactly(SARA + ": PL-1 completed: 350.00 EGP");
        assertThat(saved.all()).extracting(Notification::getStatus)
                .containsExactly(NotificationStatus.SENT, NotificationStatus.SENT);
    }

    @Test
    void aFailedPaymentSendsAnSmsWithTheReason() {
        service.handle(PaymentFailedEvent.of(NOW, "PL-2", SARA, "ELECTROCO", AMOUNT, "meter not found"));

        assertThat(sms.sent).containsExactly(SARA_PHONE + ": Payment PL-2 failed: meter not found.");
        assertThat(push.sent).isEmpty();
    }

    @Test
    void anOutcomeWithoutTemplatesSendsNothing() {
        service.handle(PaymentRejectedEvent.of(NOW, "PL-3", SARA, "ELECTROCO", AMOUNT, "account blocked"));

        assertThat(saved.all()).isEmpty();
    }

    @Test
    void theSameEventTwiceSendsOnlyOnce() {
        PaymentCompletedEvent event = completed("PL-4");

        service.handle(event);
        service.handle(event);

        assertThat(sms.sent).hasSize(1);
        assertThat(saved.all()).hasSize(2);
    }

    @Test
    void hardCase5TheSmsProviderIsDownSoTheSmsIsUndeliveredAfterThreeAttempts() {
        sms.down = true;

        service.handle(completed("PL-5"));
        assertThat(sms(saved).getStatus()).isEqualTo(NotificationStatus.PENDING);
        service.retryDue();
        assertThat(sms(saved).getStatus()).isEqualTo(NotificationStatus.PENDING);
        service.retryDue();

        Notification undelivered = sms(saved);
        assertThat(undelivered.getStatus()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(undelivered.getAttempts()).isEqualTo(3);
        assertThat(undelivered.getLastError()).isEqualTo("SMS provider is down");
        assertThat(sms.tries).isEqualTo(3);
        // the push message is not affected by the SMS provider
        assertThat(push.sent).hasSize(1);
        // an undelivered message is never tried again
        assertThat(service.retryDue()).isZero();
        assertThat(sms.tries).isEqualTo(3);
    }

    @Test
    void aRetryThatWorksMakesTheMessageSent() {
        sms.down = true;
        service.handle(completed("PL-6"));

        sms.down = false;
        assertThat(service.retryDue()).isEqualTo(1);

        assertThat(sms(saved).getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(sms(saved).getAttempts()).isEqualTo(2);
        assertThat(sms.sent).hasSize(1);
    }

    @Test
    void nothingToRetryWhenEverythingWasSent() {
        service.handle(completed("PL-7"));

        assertThat(service.retryDue()).isZero();
    }

    private static PaymentCompletedEvent completed(String reference) {
        return PaymentCompletedEvent.of(NOW, reference, SARA, "ELECTROCO", AMOUNT, Money.egp("2.50"), false);
    }

    private static Notification sms(InMemoryNotifications saved) {
        return saved.all().stream().filter(n -> n.getChannel() == NotificationChannel.SMS).findFirst().orElseThrow();
    }

    /** Completed: SMS and push. Failed: SMS only. Rejected: none. */
    private static final class Templates implements NotificationTemplateRepository {

        private final List<NotificationTemplate> all = List.of(
                new NotificationTemplate(UUID.randomUUID(), PaymentMessage.COMPLETED, NotificationChannel.SMS,
                        "Payment {reference} of {amount} to {biller} is complete."),
                new NotificationTemplate(UUID.randomUUID(), PaymentMessage.COMPLETED, NotificationChannel.PUSH,
                        "{reference} completed: {amount}"),
                new NotificationTemplate(UUID.randomUUID(), PaymentMessage.FAILED, NotificationChannel.SMS,
                        "Payment {reference} failed: {reason}."));

        @Override
        public List<NotificationTemplate> findByCode(String code) {
            return all.stream().filter(t -> t.code().equals(code)).toList();
        }
    }

    private static final class FakeSender implements NotificationSender {

        private final NotificationChannel channel;
        private final List<String> sent = new ArrayList<>();
        private boolean down;
        private int tries;

        FakeSender(NotificationChannel channel) {
            this.channel = channel;
        }

        @Override
        public NotificationChannel channel() {
            return channel;
        }

        @Override
        public void send(String recipient, String body) {
            tries++;
            if (down) {
                throw new IllegalStateException(channel + " provider is down");
            }
            sent.add(recipient + ": " + body);
        }
    }

    private static final class InMemoryNotifications implements NotificationRepository {

        private final Map<UUID, Notification> rows = new LinkedHashMap<>();

        @Override
        public Notification save(Notification notification) {
            rows.put(notification.getId(), notification);
            return notification;
        }

        @Override
        public List<Notification> findPending(int limit) {
            return rows.values().stream().filter(Notification::isPending).limit(limit).toList();
        }

        List<Notification> all() {
            return List.copyOf(rows.values());
        }
    }

    private static final class InMemoryProcessedEvents implements ProcessedEventRepository {

        private final Set<UUID> ids = new HashSet<>();

        @Override
        public boolean markProcessed(UUID eventId, Instant processedAt) {
            return ids.add(eventId);
        }
    }
}
