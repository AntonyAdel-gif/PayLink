package com.paylink.notifications.port.out;

import com.paylink.notifications.domain.NotificationChannel;

/** Sends a message on one channel (SMS provider, push service). Throws any runtime exception when sending fails. */
public interface NotificationSender {

    NotificationChannel channel();

    void send(String recipient, String body);
}
