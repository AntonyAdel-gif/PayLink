package com.paylink.billerintegration.topupnet;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.billerintegration.BillerIntegrationProperties;
import com.paylink.payment.port.in.HandleBillerCallbackUseCase;
import com.paylink.payment.port.in.dto.BillerCallbackCommand;
import com.paylink.payment.port.in.dto.CallbackOutcome;
import com.paylink.payment.port.in.dto.CallbackResult;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * FR-14: TopUpNet calls this with the final result of a top-up. The callback is translated to PayLink's
 * {@link BillerCallbackCommand} and handed to Payment Processing, which ignores duplicates (hard case 6).
 *
 * <p>Only TopUpNet may call it: the {@code X-TopUpNet-Token} header must match the shared token. A known
 * callback, a duplicate and a callback for an unknown payment are all answered 200, so TopUpNet stops
 * resending; only a missing token (401) or a body PayLink cannot read (400) is an error.
 */
@RestController
@Tag(name = "Biller callbacks")
public class TopUpNetCallbackController {

    static final String TOKEN_HEADER = "X-TopUpNet-Token";
    private static final Logger LOG = LoggerFactory.getLogger(TopUpNetCallbackController.class);

    private final HandleBillerCallbackUseCase callbacks;
    private final byte[] expectedToken;

    public TopUpNetCallbackController(HandleBillerCallbackUseCase callbacks, BillerIntegrationProperties properties) {
        this.callbacks = callbacks;
        this.expectedToken = properties.topupnet().callbackToken().getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/api/v1/callbacks/topupnet")
    @Operation(summary = "TopUpNet reports the final result of a top-up (called by TopUpNet, not by users)")
    public ResponseEntity<Map<String, String>> callback(
            @RequestHeader(name = TOKEN_HEADER, required = false) String token,
            @RequestBody TopUpNetCallback callback) {
        if (token == null || !MessageDigest.isEqual(expectedToken, token.getBytes(StandardCharsets.UTF_8))) {
            LOG.warn("TopUpNet callback refused: missing or wrong {}", TOKEN_HEADER);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("code", "INVALID_CALLBACK_TOKEN", "message", "Callback token missing or wrong"));
        }
        CallbackOutcome outcome = outcomeOf(callback);
        if (outcome == null || callback.requestId() == null || callback.requestId().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", "INVALID_CALLBACK", "message", "requestId and status SUCCESS or FAILED"
                            + " are required"));
        }
        CallbackResult result = callbacks.handle(new BillerCallbackCommand(TopUpNetAdapter.CODE,
                callbackId(callback), callback.requestId(), outcome, callback.transactionId(),
                outcome == CallbackOutcome.FAILED ? callback.failureCode() : null,
                outcome == CallbackOutcome.FAILED ? TopUpNetMessages.failure(callback.failureCode()) : null));
        return ResponseEntity.ok(Map.of("result", result.name()));
    }

    /**
     * The same top-up result always gets the same id, so a resent callback is recognised as a duplicate.
     * TopUpNet's transaction id is unique per top-up; the request id is the fallback.
     */
    static String callbackId(TopUpNetCallback callback) {
        String id = callback.transactionId() != null && !callback.transactionId().isBlank()
                ? callback.transactionId() : callback.requestId();
        return id + ":" + callback.status();
    }

    private static CallbackOutcome outcomeOf(TopUpNetCallback callback) {
        if ("SUCCESS".equals(callback.status())) {
            return CallbackOutcome.SUCCESS;
        }
        if ("FAILED".equals(callback.status())) {
            return CallbackOutcome.FAILED;
        }
        return null;
    }

    /** TopUpNet's callback body. */
    public record TopUpNetCallback(String requestId, String transactionId, String status, String msisdn,
                                   BigDecimal amount, String failureCode, Instant completedAt) {
    }
}
