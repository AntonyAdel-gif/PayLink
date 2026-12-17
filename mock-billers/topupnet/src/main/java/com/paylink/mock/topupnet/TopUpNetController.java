package com.paylink.mock.topupnet;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.mock.common.ReceivedPayment;

/** TopUpNet's REST/JSON API. Examples are in mock-billers/README.md. */
@RestController
public class TopUpNetController {

    private final TopUpNetBiller biller;
    private final CallbackSettings callbackSettings;

    public TopUpNetController(TopUpNetBiller biller, CallbackSettings callbackSettings) {
        this.biller = biller;
        this.callbackSettings = callbackSettings;
    }

    /**
     * Requests a top-up. 202 ACCEPTED (result comes by callback), or 422 REJECTED at once in REFUSE mode.
     * A repeated requestId returns its current status without topping up again.
     */
    @PostMapping("/api/topups")
    public ResponseEntity<TopUpResponse> topUp(@RequestBody TopUpRequest request) {
        ReceivedPayment payment = biller.accept(request.requestId(), request.msisdn(), request.amount(),
                request.callbackUrl());
        TopUpResponse body = TopUpResponse.of(payment);
        return switch (payment.status()) {
            case PENDING -> ResponseEntity.accepted().body(body);
            case REFUSED -> ResponseEntity.unprocessableContent().body(body);
            default -> ResponseEntity.ok(body);
        };
    }

    /** Current status of a top-up: PENDING, SUCCESS, FAILED or REJECTED. Used to re-query lost callbacks. */
    @GetMapping("/api/topups/{requestId}")
    public TopUpResponse status(@PathVariable String requestId) {
        return TopUpResponse.of(biller.status(requestId));
    }

    @GetMapping("/admin/callbacks")
    public CallbackSettings.Settings getCallbackSettings() {
        return callbackSettings.get();
    }

    /** Example: {"outcome":"FAILED"}, {"duplicate":true} (hard case 6) or {"suppress":true}. */
    @PutMapping("/admin/callbacks")
    public CallbackSettings.Settings setCallbackSettings(@RequestBody CallbackSettings.Settings settings) {
        callbackSettings.set(settings);
        return settings;
    }

    @ExceptionHandler(TopUpNetException.class)
    public ResponseEntity<ErrorResponse> error(TopUpNetException ex) {
        return ResponseEntity.status(HttpStatus.valueOf(ex.httpStatus()))
                .body(new ErrorResponse(ex.code(), ex.getMessage()));
    }

    /** POST /api/topups body. {@code callbackUrl} is optional (default: the configured PayLink URL). */
    public record TopUpRequest(String requestId, String msisdn, BigDecimal amount, String callbackUrl) {
    }

    /** Top-up answer. */
    public record TopUpResponse(String requestId, String transactionId, String status, String msisdn,
                                BigDecimal amount, String failureCode, Instant receivedAt) {

        static TopUpResponse of(ReceivedPayment payment) {
            String status = switch (payment.status()) {
                case PENDING -> "ACCEPTED";
                case PAID -> "SUCCESS";
                case FAILED -> "FAILED";
                case REFUSED -> "REJECTED";
            };
            return new TopUpResponse(payment.paymentReference(), payment.billerReference(), status,
                    payment.account(), payment.amount(), payment.errorCode(), payment.receivedAt());
        }
    }

    /** Error body: {"code":"INVALID_MSISDN","message":"..."}. */
    public record ErrorResponse(String code, String message) {
    }
}
