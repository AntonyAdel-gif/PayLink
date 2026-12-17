package com.paylink.notifications.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;
import com.paylink.common.events.PaymentCompletedEvent;
import com.paylink.common.events.PaymentFailedEvent;
import com.paylink.common.events.PaymentRefundedEvent;
import com.paylink.common.events.PaymentRejectedEvent;
import com.paylink.common.events.PaymentUnknownEvent;

/** Payment events turned into a template code and placeholder values, and templates filled in. */
class PaymentMessageTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final UUID PAYER = UUID.randomUUID();
    private static final Money AMOUNT = Money.egp("350.00");

    @Test
    void aCompletedPaymentHasTheAmountReferenceAndFee() {
        PaymentMessage message = PaymentMessage.of(PaymentCompletedEvent.of(NOW, "PL-1", PAYER, "ELECTROCO", AMOUNT,
                Money.egp("2.50"), false));

        assertThat(message.templateCode()).isEqualTo(PaymentMessage.COMPLETED);
        assertThat(message.values()).containsEntry("reference", "PL-1").containsEntry("amount", "350.00 EGP")
                .containsEntry("biller", "ELECTROCO").containsEntry("fee", "2.50 EGP");
    }

    @Test
    void aFailedPaymentHasTheReason() {
        PaymentMessage message = PaymentMessage.of(PaymentFailedEvent.of(NOW, "PL-2", PAYER, "AQUACO", AMOUNT,
                "meter number not found"));

        assertThat(message.templateCode()).isEqualTo(PaymentMessage.FAILED);
        assertThat(message.values()).containsEntry("reason", "meter number not found");
    }

    @Test
    void aFailedPaymentWithoutAReasonStillSaysSomething() {
        PaymentMessage message = PaymentMessage.of(PaymentFailedEvent.of(NOW, "PL-2", PAYER, "AQUACO", AMOUNT, null));

        assertThat(message.values()).containsEntry("reason", PaymentMessage.NO_REASON);
    }

    @Test
    void otherOutcomesHaveTheirOwnCodes() {
        assertThat(PaymentMessage.of(PaymentUnknownEvent.of(NOW, "PL-3", PAYER, "ELECTROCO", AMOUNT)).templateCode())
                .isEqualTo(PaymentMessage.UNKNOWN);
        assertThat(PaymentMessage.of(PaymentRejectedEvent.of(NOW, "PL-4", PAYER, "ELECTROCO", AMOUNT, "blocked"))
                .templateCode()).isEqualTo(PaymentMessage.REJECTED);
        PaymentMessage refunded = PaymentMessage.of(PaymentRefundedEvent.of(NOW, "PL-5", PAYER, "ELECTROCO", AMOUNT,
                Money.egp("352.50")));
        assertThat(refunded.templateCode()).isEqualTo(PaymentMessage.REFUNDED);
        assertThat(refunded.values()).containsEntry("refunded", "352.50 EGP");
    }

    @Test
    void aTemplateIsFilledInAndUnknownPlaceholdersAreKept() {
        NotificationTemplate template = new NotificationTemplate(UUID.randomUUID(), "PAYMENT_COMPLETED",
                NotificationChannel.SMS, "Payment {reference} of {amount} done. {missing} $1");

        assertThat(template.render(Map.of("reference", "PL-1", "amount", "350.00 EGP")))
                .isEqualTo("Payment PL-1 of 350.00 EGP done. {missing} $1");
    }
}
