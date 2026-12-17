package com.paylink.notifications.adapter.out.sms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.port.out.NotificationSender;

/**
 * Stand-in for the SMS provider: it writes the message to the log. With {@code paylink.notifications.sms.down=true}
 * it fails every send, to show hard case 5 (payments still complete; the SMS ends UNDELIVERED after 3 attempts).
 */
@Component("mockSmsSender")
class MockSmsSender implements NotificationSender {

    private static final Logger LOG = LoggerFactory.getLogger(MockSmsSender.class);

    private final boolean down;

    MockSmsSender(@Value("${paylink.notifications.sms.down:false}") boolean down) {
        this.down = down;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.SMS;
    }

    @Override
    public void send(String recipient, String body) {
        if (down) {
            throw new IllegalStateException("SMS provider is down");
        }
        LOG.info("SMS to {}: {}", masked(recipient), body);
    }

    /** Only the last 4 digits of the phone number go to the log. */
    static String masked(String phone) {
        int keep = Math.min(4, phone.length());
        return "*".repeat(phone.length() - keep) + phone.substring(phone.length() - keep);
    }
}
