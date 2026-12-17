package com.paylink.reconciliation.adapter.out.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.reconciliation.adapter.out.config.ReconciliationProperties;
import com.paylink.reconciliation.domain.SettlementFile;
import com.paylink.reconciliation.domain.SettlementRecord;

/** Reads the CSV the mock billers produce (GET /admin/settlements/{date}). */
class CsvSettlementFileSourceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);

    @TempDir
    Path folder;

    @Test
    void readsTheMockBillersFormat() throws IOException {
        write("electroco-2026-12-15.csv", """
                payment_reference,biller_reference,account,amount,paid_at
                PL-1,ELC-000001,12345678,350.00,2026-12-15T08:42:07Z

                PL-2,,98765432,80.5,2026-12-15T09:00:00Z
                """);

        SettlementFile file = source().load("ELECTROCO", DAY).orElseThrow();

        assertThat(file.billerCode()).isEqualTo("ELECTROCO");
        assertThat(file.settlementDate()).isEqualTo(DAY);
        assertThat(file.fileName()).isEqualTo("electroco-2026-12-15.csv");
        assertThat(file.records()).containsExactly(
                new SettlementRecord(2, "PL-1", "ELC-000001", "12345678", Money.egp("350.00")),
                new SettlementRecord(4, "PL-2", "", "98765432", Money.egp("80.50")));
    }

    @Test
    void aFileWithOnlyTheHeaderHasNoRecords() throws IOException {
        write("aquaco-2026-12-15.csv", CsvSettlementFileSource.HEADER + "\n");

        assertThat(source().load("AQUACO", DAY).orElseThrow().records()).isEmpty();
    }

    @Test
    void noFileYetIsEmpty() {
        assertThat(source().load("TOPUPNET", DAY)).isEmpty();
    }

    @Test
    void aFileWithoutTheHeaderIsInvalid() throws IOException {
        write("electroco-2026-12-15.csv", "PL-1,ELC-1,123,350.00,2026-12-15T08:42:07Z\n");

        assertThatThrownBy(() -> source().load("ELECTROCO", DAY)).isInstanceOf(DomainException.class)
                .hasMessageContaining("the first line must be");
    }

    @Test
    void aLineThatCannotBeReadMakesTheWholeFileInvalid() {
        assertInvalid("PL-1,ELC-1,123,abc,2026-12-15T08:42:07Z", "line 2 has an invalid amount: abc");
        assertInvalid("PL-1,ELC-1,350.00", "line 2 has 3 columns, expected 5");
        assertInvalid(",ELC-1,123,350.00,2026-12-15T08:42:07Z", "line 2 has no payment_reference");
        assertInvalid("PL-1,ELC-1,123,350.001,2026-12-15T08:42:07Z", "line 2 has an invalid amount: 350.001");
    }

    private void assertInvalid(String line, String problem) {
        assertThatThrownBy(() -> CsvSettlementFileSource.parse("x.csv",
                List.of(CsvSettlementFileSource.HEADER, line)))
                .isInstanceOf(DomainException.class)
                .hasMessage("Settlement file x.csv " + problem);
    }

    private CsvSettlementFileSource source() {
        return new CsvSettlementFileSource(new ReconciliationProperties(folder, null, null, null));
    }

    private void write(String name, String content) throws IOException {
        Files.writeString(folder.resolve(name), content, StandardCharsets.UTF_8);
    }
}
