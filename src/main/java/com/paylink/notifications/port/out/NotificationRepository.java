package com.paylink.notifications.port.out;

import java.util.List;

import com.paylink.notifications.domain.Notification;

/** Storage of notifications (notify.notifications). */
public interface NotificationRepository {

    Notification save(Notification notification);

    /** PENDING notifications, oldest first, at most {@code limit}. */
    List<Notification> findPending(int limit);
}
