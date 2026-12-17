package com.paylink.notifications.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import com.paylink.common.domain.Money;
import com.paylink.common.events.PaymentCompletedEvent;
import com.paylink.common.events.PaymentFailedEvent;
import com.paylink.common.events.PaymentIntegrationEvent;
import com.paylink.common.events.PaymentRefundedEvent;
import com.paylink.common.events.PaymentRejectedEvent;
import com.paylink.common.events.PaymentUnknownEvent;

/**
 * What a payment event means for the customer: the template code to use and the values for its placeholders
 * ({@code reference}, {@code amount}, {@code biller}, and {@code fee}, {@code reason} or {@code refunded}).
 */
public record PaymentMessage(String templateCode, Map<String, String> values) {

    public static final String COMPLETED = "PAYMENT_COMPLETED";
    public static final String FAILED = "PAYMENT_FAILED";
    public static final String REFUNDED = "PAYMENT_REFUNDED";
    public static final String REJECTED = "PAYMENT_REJECTED";
    public static final String UNKNOWN = "PAYMENT_UNKNOWN";

    static final String NO_REASON = "no reason was given";

    public PaymentMessage {
        Objects.requireNonNull(templateCode, "templateCode");
        values = Map.copyOf(values);
    }

    public static PaymentMessage of(PaymentIntegrationEvent event) {
        Objects.requireNonNull(event, "event");
        Map<String, String> values = new HashMap<>();
        values.put("reference", event.paymentReference());
        values.put("amount", text(event.amount()));
        values.put("biller", event.billerCode());
        String code = switch (event) {
            case PaymentCompletedEvent e -> {
                values.put("fee", text(e.fee()));
                yield COMPLETED;
            }
            case PaymentFailedEvent e -> {
                values.put("reason", reason(e.reason()));
                yield FAILED;
            }
            case PaymentRefundedEvent e -> {
                values.put("refunded", text(e.refundedTotal()));
                yield REFUNDED;
            }
            case PaymentRejectedEvent e -> {
                values.put("reason", reason(e.reason()));
                yield REJECTED;
            }
            case PaymentUnknownEvent e -> UNKNOWN;
        };
        return new PaymentMessage(code, values);
    }

    private static String text(Money money) {
        return money.amount().toPlainString() + " " + money.currency();
    }

    private static String reason(String reason) {
        return reason == null || reason.isBlank() ? NO_REASON : reason;
    }
}
