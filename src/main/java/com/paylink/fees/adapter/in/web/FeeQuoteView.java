package com.paylink.fees.adapter.in.web;

import com.paylink.common.domain.Money;

/** What the customer sees before paying (US-9): amount, fee and total. */
public record FeeQuoteView(Money amount, Money fee, Money total) {
}
