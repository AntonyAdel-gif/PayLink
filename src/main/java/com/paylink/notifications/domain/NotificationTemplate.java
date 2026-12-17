package com.paylink.notifications.domain;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A message text for one payment outcome ({@code code}, e.g. PAYMENT_COMPLETED) on one channel, stored in
 * notify.notification_templates (ADR-0003). Placeholders look like {@code {reference}}.
 *
 * <p>Which messages a customer gets is decided by which templates exist: an outcome with no template (for example
 * PAYMENT_REJECTED, which the customer already sees in the API answer) sends nothing.
 */
public record NotificationTemplate(UUID id, String code, NotificationChannel channel, String text) {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z]+)}");

    public NotificationTemplate {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(text, "text");
    }

    /** The text with each placeholder replaced; a placeholder without a value is left as it is. */
    public String render(Map<String, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuilder body = new StringBuilder();
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            matcher.appendReplacement(body, Matcher.quoteReplacement(value == null ? matcher.group() : value));
        }
        matcher.appendTail(body);
        return body.toString();
    }
}
