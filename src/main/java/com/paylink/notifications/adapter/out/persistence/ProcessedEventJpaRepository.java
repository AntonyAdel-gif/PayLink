package com.paylink.notifications.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data access to {@code notify.processed_events}. */
interface ProcessedEventJpaRepository extends JpaRepository<ProcessedEventEntity, UUID> {
}
