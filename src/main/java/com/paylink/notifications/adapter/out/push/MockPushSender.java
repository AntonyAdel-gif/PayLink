package com.paylink.notifications.adapter.out.push;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.port.out.NotificationSender;

/** Stand-in for the push service: it writes the message for the user's devices to the log. */
@Component("mockPushSender")
class MockPushSender implements NotificationSender {

    private static final Logger LOG = LoggerFactory.getLogger(MockPushSender.class);

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.PUSH;
    }

    @Override
    public void send(String userId, String body) {
        LOG.info("Push to user {}: {}", userId, body);
    }
}
