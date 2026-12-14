package com.paylink.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables {@code @Async} listeners and {@code @Scheduled} jobs.
 *
 * <p>Lab 8 pitfall: a plain {@code @EventListener} runs on the publisher's thread. Notification and
 * reconciliation listeners must be {@code @Async} so a payment never waits for them (hard case 5).
 * Scheduled jobs: Unknown re-queries, notification retries, outbox relay, nightly reconciliation.
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {
}
