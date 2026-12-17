package com.paylink.billerintegration.electroco;

import java.util.Map;

import org.springframework.http.MediaType;

import com.paylink.billerintegration.resilience.BillerConnection;
import com.paylink.billerintegration.resilience.HttpAnswer;
import com.paylink.common.domain.Money;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** ElectroCo API v1: camelCase JSON, amounts in pounds, no signing. */
class ElectroCoV1Api implements ElectroCoApi {

    private static final int REFUSED = 422;

    private final JsonMapper json;

    ElectroCoV1Api(JsonMapper json) {
        this.json = json;
    }

    @Override
    public Bill inquire(BillerConnection connection, String meterNumber) {
        HttpAnswer answer = connection.call(client -> client.get()
                .uri("/api/v1/bills/{meter}", meterNumber)
                .exchange(HttpAnswer::read));
        JsonNode body = successBody(answer);
        return new Bill(body.path("meterNumber").asString(), body.path("customerName").asString(null),
                Money.egp(body.required("amountDue").decimalValue()), body.path("billNumber").asString(null));
    }

    @Override
    public Answer pay(BillerConnection connection, String reference, String meterNumber, Money amount) {
        Map<String, Object> request = Map.of("reference", reference, "meterNumber", meterNumber,
                "amount", amount.amount());
        HttpAnswer answer = connection.call(client -> client.post()
                .uri("/api/v1/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(json.writeValueAsString(request))
                .exchange(HttpAnswer::read));
        return paymentAnswer(answer);
    }

    @Override
    public Answer status(BillerConnection connection, String reference) {
        HttpAnswer answer = connection.call(client -> client.get()
                .uri("/api/v1/payments/{reference}", reference)
                .exchange(HttpAnswer::read));
        return paymentAnswer(answer);
    }

    private Answer paymentAnswer(HttpAnswer answer) {
        if (answer.status() == REFUSED) {
            JsonNode body = json.readTree(answer.body());
            return new Answer(false, null, body.path("errorCode").asString(null), body.path("message").asString(null));
        }
        JsonNode body = successBody(answer);
        boolean paid = "PAID".equals(body.path("status").asString());
        return new Answer(paid, body.path("receiptNumber").asString(null), body.path("errorCode").asString(null),
                body.path("message").asString(null));
    }

    private JsonNode successBody(HttpAnswer answer) {
        if (!answer.isSuccess()) {
            throw error(answer);
        }
        return json.readTree(answer.body());
    }

    /** v1 errors look like {"errorCode":"METER_NOT_FOUND","message":"..."}. */
    private ElectroCoCallException error(HttpAnswer answer) {
        String code = "HTTP_" + answer.status();
        String message = answer.body();
        try {
            JsonNode body = json.readTree(answer.body());
            code = body.path("errorCode").asString(code);
            message = body.path("message").asString(message);
        } catch (RuntimeException notJson) {
            // keep the status code and raw body
        }
        return new ElectroCoCallException(answer.status(), code, message);
    }
}
