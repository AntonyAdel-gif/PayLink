package com.paylink.notifications.adapter.in.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.paylink.notifications.port.in.RetryFailedNotificationsUseCase;

/** Tries failed messages again every {@code paylink.notifications.retry-interval-ms} (FR-23). */
@Component
class NotificationRetryJob {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationRetryJob.class);

    private final RetryFailedNotificationsUseCase retry;

    NotificationRetryJob(RetryFailedNotificationsUseCase retry) {
        this.retry = retry;
    }

    @Scheduled(fixedDelayString = "${paylink.notifications.retry-interval-ms:30000}",
            initialDelayString = "${paylink.notifications.retry-interval-ms:30000}")
    void retryFailedMessages() {
        int count = retry.retryDue();
        if (count > 0) {
            LOG.info("Retried {} notification(s)", count);
        }
    }
}
