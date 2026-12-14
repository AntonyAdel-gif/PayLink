package com.paylink.payment.port.out.biller;

import java.util.Map;

/** Ask a biller for a bill. {@code fields} are the service's required inputs (e.g. meterNumber). */
public record BillInquiryRequest(String billerCode, Map<String, String> fields) {

    public BillInquiryRequest {
        fields = Map.copyOf(fields);
    }
}
