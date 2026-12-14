package com.paylink.payment.port.in;

import com.paylink.payment.port.in.dto.InquireBillCommand;
import com.paylink.payment.port.in.dto.QuoteView;

/** FR-8: bill inquiry with fee and total. No payment is created. */
public interface InquireBillUseCase {

    QuoteView inquire(InquireBillCommand command);
}
