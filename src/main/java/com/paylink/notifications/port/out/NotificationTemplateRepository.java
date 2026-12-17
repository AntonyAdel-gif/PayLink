package com.paylink.notifications.port.out;

import java.util.List;

import com.paylink.notifications.domain.NotificationTemplate;

/** Message templates (notify.notification_templates). */
public interface NotificationTemplateRepository {

    /** Every template of a payment outcome, one per channel; empty when the outcome sends no message. */
    List<NotificationTemplate> findByCode(String code);
}
