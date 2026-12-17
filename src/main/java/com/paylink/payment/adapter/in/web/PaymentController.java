package com.paylink.payment.adapter.in.web;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.payment.port.in.PayBillUseCase;
import com.paylink.payment.port.in.SearchPaymentUseCase;
import com.paylink.payment.port.in.dto.PayBillCommand;
import com.paylink.payment.port.in.dto.PaymentDetailsView;
import com.paylink.payment.port.in.dto.PaymentResult;

/** Pay a bill (FR-9 to FR-13) and search a payment (FR-20). */
@RestController
@RequestMapping("/api/v1/payments")
class PaymentController {

    /** FR-10: the app sends a new key per payment and the same key when it retries that payment. */
    static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    private final PayBillUseCase payBill;
    private final SearchPaymentUseCase search;

    PaymentController(PayBillUseCase payBill, SearchPaymentUseCase search) {
        this.payBill = payBill;
        this.search = search;
    }

    /**
     * The payer ({@code X-User-Id}) is the customer, or the agent paying for a customer. Answers 201 for a new
     * payment and 200 when the key was already used (the first result, nothing charged again).
     */
    @PostMapping
    ResponseEntity<PaymentResult> pay(@RequestHeader(ActorHeader.NAME) UUID payerId,
            @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey, @Valid @RequestBody PayRequest request) {
        PaymentResult result = payBill.pay(new PayBillCommand(payerId, request.serviceId(), fieldsOf(request.fields()),
                Money.egp(request.amount())), idempotencyKey);
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(result);
    }

    /** Support looks up a payment with every state change (US-22). */
    @GetMapping("/{reference}")
    PaymentDetailsView find(@PathVariable String reference) {
        return search.findByReference(reference).orElseThrow(() -> new NotFoundException("Payment", reference));
    }

    static Map<String, String> fieldsOf(Map<String, String> fields) {
        return fields == null ? Map.of() : fields;
    }

    /** {@code fields} are the service's required inputs, e.g. {"meterNumber": "12345678"}. */
    record PayRequest(@NotNull UUID serviceId, Map<String, String> fields, @NotNull @Positive BigDecimal amount) {
    }
}
