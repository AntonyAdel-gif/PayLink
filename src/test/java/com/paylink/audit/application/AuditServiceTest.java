package com.paylink.audit.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.audit.domain.AuditCriteria;
import com.paylink.audit.domain.AuditRecord;
import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.audit.port.in.dto.AuditLogView;
import com.paylink.audit.port.in.dto.AuditSearchQuery;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import com.paylink.audit.port.out.AuditLogRepository;
import com.paylink.common.domain.Money;

class AuditServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");

    private final FakeRepository repository = new FakeRepository();
    private final AuditService service = new AuditService(repository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void recordAddsTheTimeAndStoresTheRecord() { // US-26 criterion 1
        UUID actor = UUID.randomUUID();

        service.record(new RecordAuditCommand(actor, "CUSTOMER", AuditAction.WALLET_TOPUP, "WALLET", "w-1",
                Money.egp("200.00"), "Top-up by card"));

        AuditRecord stored = repository.records.get(0);
        assertThat(stored.action()).isEqualTo("WALLET_TOPUP");
        assertThat(stored.occurredAt()).isEqualTo(NOW);
        assertThat(stored.actorId()).isEqualTo(actor);
    }

    @Test
    void searchPassesTheFiltersAndMapsTheRecords() {
        service.record(new RecordAuditCommand(UUID.randomUUID(), "ADMIN", AuditAction.BILLER_CHANGED, "BILLER",
                "ElectroCo", null, "Disabled"));

        List<AuditLogView> found = service.search(new AuditSearchQuery(null, "BILLER", "ElectroCo", null, null));

        assertThat(found).singleElement().satisfies(v -> {
            assertThat(v.action()).isEqualTo(AuditAction.BILLER_CHANGED);
            assertThat(v.reason()).isEqualTo("Disabled");
        });
        assertThat(repository.lastCriteria.entityType()).isEqualTo("BILLER");
        assertThat(repository.lastLimit).isEqualTo(AuditService.MAX_RESULTS);
    }

    private static final class FakeRepository implements AuditLogRepository {
        private final List<AuditRecord> records = new ArrayList<>();
        private AuditCriteria lastCriteria;
        private int lastLimit;

        @Override
        public void append(AuditRecord record) {
            records.add(record);
        }

        @Override
        public List<AuditRecord> search(AuditCriteria criteria, int limit) {
            lastCriteria = criteria;
            lastLimit = limit;
            return records;
        }
    }
}
