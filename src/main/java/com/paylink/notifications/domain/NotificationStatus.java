package com.paylink.notifications.domain;

/**
 * Life of a notification: PENDING until it is sent (SENT) or until every attempt failed (UNDELIVERED, FR-23).
 * SENT and UNDELIVERED are final.
 */
public enum NotificationStatus {
    PENDING,
    SENT,
    UNDELIVERED
}
