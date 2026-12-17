package com.paylink.billerintegration.electroco;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import com.paylink.billerintegration.resilience.BillerConnection;
import com.paylink.billerintegration.resilience.HttpAnswer;
import com.paylink.common.domain.Money;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * ElectroCo API v2 (Phase 2 change request): renamed snake_case fields, amounts in whole piasters
 * (1 EGP = 100 piasters) and every request signed with {@link ElectroCoSigner}.
 */
class ElectroCoV2Api implements ElectroCoApi {

    private static final int REFUSED = 422;

    private final JsonMapper json;
    private final ElectroCoSigner signer;
    private final Clock clock;

    ElectroCoV2Api(JsonMapper json, ElectroCoSigner signer, Clock clock) {
        this.json = json;
        this.signer = signer;
        this.clock = clock;
    }

    @Override
    public Bill inquire(BillerConnection connection, String meterNumber) {
        HttpAnswer answer = send(connection, HttpMethod.GET,
                "/api/v2/bills?meter_id=" + URLEncoder.encode(meterNumber, StandardCharsets.UTF_8), null);
        JsonNode body = successBody(answer);
        return new Bill(body.path("meter_id").asString(), body.path("holder_name").asString(null),
                fromPiasters(body.required("due_amount_piasters").longValue()),
                body.path("invoice_no").asString(null));
    }

    @Override
    public Answer pay(BillerConnection connection, String reference, String meterNumber, Money amount) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("payment_ref", reference);
        request.put("meter_id", meterNumber);
        request.put("amount_piasters", toPiasters(amount));
        return paymentAnswer(send(connection, HttpMethod.POST, "/api/v2/payments", json.writeValueAsString(request)));
    }

    @Override
    public Answer status(BillerConnection connection, String reference) {
        return paymentAnswer(send(connection, HttpMethod.GET,
                "/api/v2/payments/" + URLEncoder.encode(reference, StandardCharsets.UTF_8), null));
    }

    static long toPiasters(Money amount) {
        return amount.amount().movePointRight(2).longValueExact();
    }

    static Money fromPiasters(long piasters) {
        return Money.egp(BigDecimal.valueOf(piasters, 2));
    }

    /**
     * Sends a signed request. The exact path and body bytes that are signed are the ones sent, so the URI is
     * built here (not by the client's URI template, which could encode it differently).
     */
    private HttpAnswer send(BillerConnection connection, HttpMethod method, String path, String body) {
        URI base = URI.create(connection.settings().baseUrl());
        String basePath = base.getRawPath() == null ? "" : base.getRawPath();
        String pathAndQuery = basePath + path;
        String timestamp = String.valueOf(clock.instant().getEpochSecond());
        String signature = signer.sign(method.name(), pathAndQuery, timestamp, body);
        URI uri = URI.create(connection.settings().baseUrl() + path);
        return connection.call(client -> {
            var request = client.method(method).uri(uri)
                    .header(ElectroCoSigner.TIMESTAMP_HEADER, timestamp)
                    .header(ElectroCoSigner.SIGNATURE_HEADER, signature);
            if (body != null) {
                request.contentType(MediaType.APPLICATION_JSON).body(body);
            }
            return request.exchange(HttpAnswer::read);
        });
    }

    private Answer paymentAnswer(HttpAnswer answer) {
        JsonNode body = answer.status() == REFUSED ? json.readTree(answer.body()) : successBody(answer);
        boolean paid = "SETTLED".equals(body.path("state").asString());
        return new Answer(paid, body.path("receipt_no").asString(null), body.path("decline_code").asString(null),
                null);
    }

    private JsonNode successBody(HttpAnswer answer) {
        if (!answer.isSuccess()) {
            throw error(answer);
        }
        return json.readTree(answer.body());
    }

    /** v2 errors look like {"error":{"code":"UNKNOWN_METER","detail":"..."}}. */
    private ElectroCoCallException error(HttpAnswer answer) {
        String code = "HTTP_" + answer.status();
        String message = answer.body();
        try {
            JsonNode error = json.readTree(answer.body()).path("error");
            code = error.path("code").asString(code);
            message = error.path("detail").asString(message);
        } catch (RuntimeException notJson) {
            // keep the status code and raw body
        }
        return new ElectroCoCallException(answer.status(), code, message);
    }
}
