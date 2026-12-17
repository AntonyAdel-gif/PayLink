package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import com.paylink.common.domain.Money;
import com.paylink.common.events.IntegrationEventJson;
import com.paylink.common.events.SettlementMatchedEvent;
import com.paylink.common.messaging.EventTopology;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.out.biller.BillerResult;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * The outbox end to end with a real RabbitMQ: payment events leave the outbox and reach the queues, and a
 * settlement match on {@code payment.settlement-events} completes an Unknown payment (hard case 2's last step).
 */
class OutboxDeliveryIT extends HardCaseTestBase {

    private static final Duration WAIT = Duration.ofSeconds(15);

    @Autowired
    RabbitTemplate rabbit;

    @Test
    void aCompletedPaymentEventIsSentToRabbitMqAndMarkedSent() {
        AccountView sara = customerWith("1000.00");

        PaymentResult paid = pay(sara, "350.00", "OUT-1");

        waitUntil(() -> jdbc.queryForObject("select count(*) from payment.outbox_events where sent_at is not null"
                + " and payload like ?", Integer.class, "%" + paid.reference() + "%") == 1);
        // the reconciliation queue receives payment.completed; read until this payment's event turns up
        waitUntil(() -> {
            Message message = rabbit.receive(EventTopology.RECONCILIATION_QUEUE, 1000);
            return message != null && new String(message.getBody(), StandardCharsets.UTF_8)
                    .contains("\"paymentReference\":\"" + paid.reference() + "\"");
        });
    }

    @Test
    void aSettlementMatchCompletesAnUnknownPayment() {
        BILLER.answer = BillerResult.timeout();
        AccountView sara = customerWith("1000.00");
        PaymentResult unknown = pay(sara, "350.00", "OUT-2");
        assertThat(unknown.status()).isEqualTo("UNKNOWN");

        SettlementMatchedEvent matched = SettlementMatchedEvent.of(Instant.now(), unknown.reference(), "ELECTROCO",
                "ELC-SETTLED", LocalDate.now());
        Message message = MessageBuilder.withBody(IntegrationEventJson.write(matched)
                .getBytes(StandardCharsets.UTF_8)).setContentType(MessageProperties.CONTENT_TYPE_JSON).build();
        rabbit.send(EventTopology.EXCHANGE, SettlementMatchedEvent.ROUTING_KEY, message);

        waitUntil(() -> "COMPLETED".equals(jdbc.queryForObject(
                "select status from payment.payments where reference = ?", String.class, unknown.reference())));
        assertThat(balances.getBalance(sara.walletId()).held()).isEqualTo(Money.egp("0.00"));
        assertThat(available(sara)).isEqualTo(Money.egp("647.50"));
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
