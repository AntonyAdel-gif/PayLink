package com.paylink.billerintegration.topupnet;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import com.paylink.billerintegration.BillerIntegrationProperties;
import com.paylink.billerintegration.resilience.BillerConnection;
import com.paylink.billerintegration.resilience.BulkheadFullException;
import com.paylink.billerintegration.resilience.HttpAnswer;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryException;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TopUpNet adapter (Adapter pattern). TopUpNet is asynchronous: a top-up is answered "accepted" (202) and
 * the final SUCCESS or FAILED arrives later at {@link TopUpNetCallbackController}. If the callback never
 * comes, Payment's re-query job asks {@link #queryStatus}.
 *
 * <p>Mobile top-ups have no bill, so {@link #inquire} is refused: the customer enters the amount.
 */
@Component
public class TopUpNetAdapter implements BillerGateway {

    public static final String CODE = "TOPUPNET";
    private static final Logger LOG = LoggerFactory.getLogger(TopUpNetAdapter.class);
    private static final int ACCEPTED = 202;
    private static final int REJECTED = 422;
    private static final int NOT_FOUND = 404;
    private static final int UNAVAILABLE = 503;

    private final BillerConnection connection;
    private final String callbackUrl;
    private final JsonMapper json = JsonMapper.builder().build();

    public TopUpNetAdapter(BillerIntegrationProperties properties) {
        BillerIntegrationProperties.TopUpNet settings = properties.topupnet();
        this.connection = new BillerConnection(properties.connection(CODE, settings.baseUrl(), settings.timeout(),
                settings.maxConcurrentCalls()));
        this.callbackUrl = settings.callbackUrl();
    }

    @Override
    public String billerCode() {
        return CODE;
    }

    @Override
    public BillInfo inquire(BillInquiryRequest request) {
        throw new BillInquiryException("INQUIRY_NOT_SUPPORTED",
                "Mobile top-ups have no bill to look up; enter the amount to top up");
    }

    @Override
    public BillerResult pay(BillerPaymentRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", request.paymentReference());
        body.put("msisdn", request.accountRef());
        body.put("amount", request.amount().amount());
        if (callbackUrl != null && !callbackUrl.isBlank()) {
            body.put("callbackUrl", callbackUrl);
        }
        HttpAnswer answer;
        try {
            String text = json.writeValueAsString(body);
            answer = connection.call(client -> client.post()
                    .uri("/api/topups")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(text)
                    .exchange(HttpAnswer::read));
        } catch (BulkheadFullException ex) {
            LOG.warn("Top-up {} not sent: {}", request.paymentReference(), ex.getMessage());
            return BillerResult.refused("BILLER_BUSY", "TopUpNet is busy, the top-up was not sent");
        } catch (RestClientException ex) {
            LOG.warn("Top-up {} got no answer from TopUpNet: {}", request.paymentReference(), ex.getMessage());
            return BillerResult.timeout();
        }
        if (answer.status() == UNAVAILABLE) {
            return BillerResult.refused("BILLER_UNAVAILABLE", "TopUpNet is unavailable, the top-up was not taken");
        }
        if (answer.isClientError() && answer.status() != REJECTED) {
            return refusedFromError(answer);
        }
        return statusResult(request.paymentReference(), answer);
    }

    @Override
    public BillerResult queryStatus(String paymentReference) {
        HttpAnswer answer;
        try {
            answer = connection.call(client -> client.get()
                    .uri("/api/topups/{requestId}", paymentReference)
                    .exchange(HttpAnswer::read));
        } catch (RestClientException | BulkheadFullException ex) {
            LOG.warn("Re-query of {} at TopUpNet got no answer: {}", paymentReference, ex.getMessage());
            return BillerResult.timeout();
        }
        if (answer.status() == NOT_FOUND) {
            return BillerResult.refused("NOT_RECEIVED", "TopUpNet never received the top-up");
        }
        return statusResult(paymentReference, answer);
    }

    /**
     * TopUpNet's status: ACCEPTED (still working), SUCCESS, FAILED or REJECTED. FAILED and REJECTED are
     * refusals; anything unreadable is no answer.
     */
    private BillerResult statusResult(String reference, HttpAnswer answer) {
        if (!answer.isSuccess() && answer.status() != REJECTED) {
            LOG.warn("TopUpNet answered {} for {}: {}", answer.status(), reference, answer.body());
            return BillerResult.timeout();
        }
        try {
            JsonNode body = json.readTree(answer.body());
            String transactionId = body.path("transactionId").asString(null);
            return switch (body.path("status").asString("")) {
                case "ACCEPTED" -> BillerResult.accepted(transactionId);
                case "SUCCESS" -> BillerResult.paid(transactionId);
                case "FAILED", "REJECTED" -> BillerResult.refused(body.path("failureCode").asString("TOPUP_FAILED"),
                        TopUpNetMessages.failure(body.path("failureCode").asString(null)));
                default -> {
                    LOG.warn("TopUpNet sent an unknown status for {}: {}", reference, answer.body());
                    yield BillerResult.timeout();
                }
            };
        } catch (JacksonException ex) {
            LOG.warn("TopUpNet sent an unreadable answer for {}: {}", reference, ex.getMessage());
            return BillerResult.timeout();
        }
    }

    /** A 4xx such as INVALID_MSISDN: TopUpNet rejected the request, nothing was topped up. */
    private BillerResult refusedFromError(HttpAnswer answer) {
        String code = "HTTP_" + answer.status();
        try {
            code = json.readTree(answer.body()).path("code").asString(code);
        } catch (JacksonException notJson) {
            // keep the HTTP status as the code
        }
        return BillerResult.refused(code, TopUpNetMessages.failure(code));
    }
}
