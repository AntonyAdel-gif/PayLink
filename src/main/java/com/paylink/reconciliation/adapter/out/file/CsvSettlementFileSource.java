package com.paylink.reconciliation.adapter.out.file;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.reconciliation.adapter.out.config.ReconciliationProperties;
import com.paylink.reconciliation.domain.SettlementFile;
import com.paylink.reconciliation.domain.SettlementRecord;
import com.paylink.reconciliation.port.out.SettlementFileSource;

/**
 * Reads {@code <settlement-dir>/<biller>-<yyyy-MM-dd>.csv}, e.g. electroco-2026-12-15.csv, in the format the mock
 * billers produce ({@code GET /admin/settlements/{date}}):
 *
 * <pre>
 * payment_reference,biller_reference,account,amount,paid_at
 * PL-20261215-000123,ELC-000001,12345678,350.00,2026-12-15T08:42:07Z
 * </pre>
 *
 * Blank lines are skipped. Any other line that cannot be read makes the whole file invalid: a report built from
 * half a file would show false differences.
 */
@Component
class CsvSettlementFileSource implements SettlementFileSource {

    static final String HEADER = "payment_reference,biller_reference,account,amount,paid_at";

    private final Path folder;

    CsvSettlementFileSource(ReconciliationProperties properties) {
        this.folder = properties.settlementDir();
    }

    @Override
    public Optional<SettlementFile> load(String billerCode, LocalDate settlementDate) {
        String fileName = billerCode.toLowerCase(Locale.ROOT) + "-" + settlementDate + ".csv";
        Path path = folder.resolve(fileName);
        if (!Files.isRegularFile(path)) {
            return Optional.empty();
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw invalid(fileName, "cannot be read: " + ex.getMessage());
        }
        return Optional.of(new SettlementFile(billerCode, settlementDate, fileName, parse(fileName, lines)));
    }

    static List<SettlementRecord> parse(String fileName, List<String> lines) {
        if (lines.isEmpty() || !HEADER.equals(stripBom(lines.getFirst()).strip())) {
            throw invalid(fileName, "the first line must be " + HEADER);
        }
        List<SettlementRecord> records = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (!line.isEmpty()) {
                records.add(record(fileName, i + 1, line));
            }
        }
        return records;
    }

    private static SettlementRecord record(String fileName, int lineNumber, String line) {
        String[] cells = line.split(",", -1);
        if (cells.length != 5) {
            throw invalid(fileName, "line " + lineNumber + " has " + cells.length + " columns, expected 5");
        }
        String reference = cells[0].strip();
        if (reference.isEmpty()) {
            throw invalid(fileName, "line " + lineNumber + " has no payment_reference");
        }
        Money amount;
        try {
            amount = Money.egp(new BigDecimal(cells[3].strip()));
        } catch (IllegalArgumentException ex) {
            throw invalid(fileName, "line " + lineNumber + " has an invalid amount: " + cells[3].strip());
        }
        return new SettlementRecord(lineNumber, reference, cells[1].strip(), cells[2].strip(), amount);
    }

    private static String stripBom(String line) {
        return line.startsWith("\uFEFF") ? line.substring(1) : line;
    }

    private static DomainException invalid(String fileName, String problem) {
        return new DomainException("INVALID_SETTLEMENT_FILE", "Settlement file " + fileName + " " + problem);
    }
}
