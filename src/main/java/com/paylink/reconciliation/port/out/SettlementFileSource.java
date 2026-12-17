package com.paylink.reconciliation.port.out;

import java.time.LocalDate;
import java.util.Optional;

import com.paylink.reconciliation.domain.SettlementFile;

/** Where the billers' settlement files come from (a folder today). */
public interface SettlementFileSource {

    /**
     * @return the file, or empty if the biller has not delivered it
     * @throws com.paylink.common.domain.DomainException INVALID_SETTLEMENT_FILE if it cannot be read
     */
    Optional<SettlementFile> load(String billerCode, LocalDate settlementDate);
}
