package com.paylink.notifications.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.DomainException;

/** The retry rule of FR-23: 3 failed attempts, then UNDELIVERED. */
class NotificationTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final NotificationTemplate SMS = new NotificationTemplate(UUID.randomUUID(), "PAYMENT_COMPLETED",
            NotificationChannel.SMS, "text");

    private final Notification sms = Notification.create(UUID.randomUUID(), "PL-1", SMS, "01012345678", "Paid", NOW);

    @Test
    void aNewNotificationIsPendingWithNoAttempts() {
        assertThat(sms.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(sms.getAttempts()).isZero();
        assertThat(sms.getChannel()).isEqualTo(NotificationChannel.SMS);
        assertThat(sms.getTemplateId()).isEqualTo(SMS.id());
    }

    @Test
    void aSentNotificationIsSent() {
        sms.recordSent(NOW);

        assertThat(sms.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(sms.getAttempts()).isEqualTo(1);
        assertThat(sms.getLastAttemptAt()).isEqualTo(NOW);
    }

    @Test
    void itStaysPendingAfterOneAndTwoFailures() {
        sms.recordFailure("provider down", NOW, 3);
        assertThat(sms.getStatus()).isEqualTo(NotificationStatus.PENDING);

        sms.recordFailure("provider down", NOW.plusSeconds(30), 3);
        assertThat(sms.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(sms.getAttempts()).isEqualTo(2);
        assertThat(sms.getLastError()).isEqualTo("provider down");
    }

    @Test
    void theThirdFailureMakesItUndelivered() {
        sms.recordFailure("provider down", NOW, 3);
        sms.recordFailure("provider down", NOW, 3);
        sms.recordFailure("provider down", NOW, 3);

        assertThat(sms.getStatus()).isEqualTo(NotificationStatus.UNDELIVERED);
        assertThat(sms.getAttempts()).isEqualTo(3);
    }

    @Test
    void aSuccessAfterAFailureIsSent() {
        sms.recordFailure("provider down", NOW, 3);
        sms.recordSent(NOW.plusSeconds(30));

        assertThat(sms.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(sms.getAttempts()).isEqualTo(2);
        assertThat(sms.getLastError()).isNull();
    }

    @Test
    void anUndeliveredNotificationIsNeverTriedAgain() {
        for (int i = 0; i < 3; i++) {
            sms.recordFailure("provider down", NOW, 3);
        }

        assertThatThrownBy(() -> sms.recordSent(NOW)).isInstanceOf(DomainException.class)
                .hasMessageContaining("UNDELIVERED");
        assertThatThrownBy(() -> sms.recordFailure("x", NOW, 3)).isInstanceOf(DomainException.class);
    }

    @Test
    void aLongErrorIsCut() {
        sms.recordFailure("x".repeat(800), NOW, 3);

        assertThat(sms.getLastError()).hasSize(Notification.MAX_ERROR_LENGTH);
    }
}
