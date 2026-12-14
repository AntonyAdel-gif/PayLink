package com.paylink.payment.port.out.biller;

import com.paylink.common.domain.Money;

/** A biller's answer to an inquiry, already converted to PayLink's terms (EGP, Money). */
public record BillInfo(String accountRef, String customerName, Money amountDue, String billNumber) {
}
