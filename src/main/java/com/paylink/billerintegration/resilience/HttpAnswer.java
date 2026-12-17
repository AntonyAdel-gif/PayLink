package com.paylink.billerintegration.resilience;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpRequest;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;

/**
 * A biller's raw HTTP answer: status code and body text. Adapters read every status themselves (instead of
 * letting the client throw on 4xx/5xx), because for a biller a 422 refusal is a normal answer.
 */
public record HttpAnswer(int status, String body) {

    /** Use as {@code .exchange(HttpAnswer::read)}. */
    public static HttpAnswer read(HttpRequest request, ConvertibleClientHttpResponse response) throws IOException {
        try (InputStream in = response.getBody()) {
            return new HttpAnswer(response.getStatusCode().value(),
                    new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    public boolean isSuccess() {
        return status >= 200 && status < 300;
    }

    public boolean isClientError() {
        return status >= 400 && status < 500;
    }
}
