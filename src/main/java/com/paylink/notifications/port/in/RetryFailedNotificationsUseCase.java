package com.paylink.notifications.port.in;

/** FR-23: retry failed messages; after 3 attempts a message is marked UNDELIVERED. */
public interface RetryFailedNotificationsUseCase {

    /** @return how many messages were retried */
    int retryDue();
}
