package com.paylink.payment.adapter.in.web;

import java.util.Map;
import java.util.UUID;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.payment.port.in.InquireBillUseCase;
import com.paylink.payment.port.in.dto.InquireBillCommand;
import com.paylink.payment.port.in.dto.QuoteView;

/** FR-8: ask the biller what is owed and show amount, fee and total. No payment is created. */
@RestController
class BillInquiryController {

    private final InquireBillUseCase inquire;

    BillInquiryController(InquireBillUseCase inquire) {
        this.inquire = inquire;
    }

    @PostMapping("/api/v1/services/{serviceId}/inquiry")
    QuoteView inquire(@PathVariable UUID serviceId, @RequestBody(required = false) InquiryRequest request) {
        Map<String, String> fields = request == null ? Map.of() : PaymentController.fieldsOf(request.fields());
        return inquire.inquire(new InquireBillCommand(serviceId, fields));
    }

    /** The service's required inputs, e.g. {"meterNumber": "12345678"}. */
    record InquiryRequest(Map<String, String> fields) {
    }
}
