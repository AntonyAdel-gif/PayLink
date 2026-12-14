package com.paylink.audit.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

class AuditRecordTest {

    private static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");

    @Test
    void recordStoresWhoWhatWhenAndWhy() {
        UUID actor = UUID.randomUUID();

        AuditRecord record = AuditRecord.create(actor, "CUSTOMER", "WALLET_TOPUP", "WALLET", "w-1",
                Money.egp("200.00"), "Top-up by card", NOW);

        assertThat(record.id()).isNotNull();
        assertThat(record.actorId()).isEqualTo(actor);
        assertThat(record.occurredAt()).isEqualTo(NOW);
    }

    @Test
    void onlySystemActionsMayHaveNoActor() {
        assertThat(AuditRecord.create(null, AuditRecord.SYSTEM_ROLE, "ACCOUNT_BLOCKED", "USER", "u-1", null,
                "Velocity limit", NOW).actorId()).isNull();
        assertThatThrownBy(() -> AuditRecord.create(null, "ADMIN", "BILLER_CHANGED", "BILLER", "b-1", null,
                "Disabled", NOW)).isInstanceOf(DomainException.class);
    }

    @Test
    void reasonAndEntityAreRequired() {
        assertThatThrownBy(() -> AuditRecord.create(null, "SYSTEM", "X", "USER", "u", null, " ", NOW))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> AuditRecord.create(null, "SYSTEM", "X", "USER", null, null, "r", NOW))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void searchPeriodMustBeInOrder() {
        assertThatThrownBy(() -> new AuditCriteria(null, null, null, NOW, NOW.minusSeconds(1)))
                .isInstanceOf(DomainException.class);
    }
}
