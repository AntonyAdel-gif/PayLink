package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * Hard case 5 (FR-23, US-25): the SMS provider is down when a payment completes. The payment still becomes
 * Completed, the SMS is tried 3 times and then marked UNDELIVERED, and the push message is sent anyway. The event
 * travels the real way: outbox, RabbitMQ, the Notifications listener and its retry job.
 */
class HardCase5SmsProviderDownIT extends HardCaseTestBase {

    private static final Duration WAIT = Duration.ofSeconds(20);

    @Test
    void theSmsProviderIsDownButThePaymentCompletesAndTheSmsIsUndeliveredAfterThreeAttempts() {
        doThrow(new IllegalStateException("SMS provider is down")).when(sms).send(anyString(), anyString());
        AccountView sara = customerWith("1000.00");

        PaymentResult paid = pay(sara, "350.00", "HC5-1");

        assertThat(paid.status()).isEqualTo("COMPLETED");
        assertThat(available(sara)).isEqualTo(Money.egp("647.50"));
        waitUntil(() -> "UNDELIVERED".equals(status(paid, "SMS")));
        assertThat(jdbc.queryForObject("select attempts from notify.notifications where payment_reference = ?"
                + " and channel = 'SMS'", Integer.class, paid.reference())).isEqualTo(3);
        verify(sms, times(3)).send(eq(sara.phoneNumber()), anyString());
        waitUntil(() -> "SENT".equals(status(paid, "PUSH")));
        // the payment is untouched by the notification failure
        assertThat(jdbc.queryForObject("select status from payment.payments where reference = ?", String.class,
                paid.reference())).isEqualTo("COMPLETED");
    }

    @Test
    void whenTheProviderWorksTheCustomerGetsAnSmsAndAPushWithTheAmountAndReference() {
        AccountView sara = customerWith("1000.00");

        PaymentResult paid = pay(sara, "350.00", "HC5-2");

        waitUntil(() -> "SENT".equals(status(paid, "SMS")) && "SENT".equals(status(paid, "PUSH")));
        String body = jdbc.queryForObject("select body from notify.notifications where payment_reference = ?"
                + " and channel = 'SMS'", String.class, paid.reference());
        assertThat(body).contains(paid.reference()).contains("350.00 EGP");
    }

    private String status(PaymentResult payment, String channel) {
        return jdbc.query("select status from notify.notifications where payment_reference = ? and channel = ?",
                rs -> rs.next() ? rs.getString(1) : null, payment.reference(), channel);
    }

    private static void waitUntil(Supplier<Boolean> condition) {
        Instant deadline = Instant.now().plus(WAIT);
        while (Instant.now().isBefore(deadline)) {
            if (Boolean.TRUE.equals(condition.get())) {
                return;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new AssertionError("condition not met within " + WAIT.toSeconds() + " s");
    }
}
