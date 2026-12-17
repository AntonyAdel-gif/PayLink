package com.paylink.mock.electroco;

import java.math.BigDecimal;
import java.time.LocalDate;

/** An electricity bill as ElectroCo stores it. Amounts in Egyptian pounds. */
public record ElectroCoBill(
        String meterNumber,
        String customerName,
        BigDecimal amountDue,
        String billNumber,
        LocalDate dueDate) {
}
