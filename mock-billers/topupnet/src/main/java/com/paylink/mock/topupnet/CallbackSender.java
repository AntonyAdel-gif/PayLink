package com.paylink.mock.topupnet;

import java.net.http.HttpClient;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.paylink.mock.common.Delays;

/** POSTs a top-up result to PayLink's callback URL, retrying when PayLink does not answer 2xx. */
@Component
public class CallbackSender {

    static final String TOKEN_HEADER = "X-TopUpNet-Token";
    private static final Logger LOG = LoggerFactory.getLogger(CallbackSender.class);

    private final RestClient client;
    private final String token;
    private final int maxAttempts;
    private final long retryDelayMs;

    public CallbackSender(@Value("${topupnet.callback-token}") String token,
                          @Value("${topupnet.callback-max-attempts}") int maxAttempts,
                          @Value("${topupnet.callback-retry-delay-ms}") long retryDelayMs) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().requestFactory(factory).build();
        this.token = token;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.retryDelayMs = retryDelayMs;
    }

    /** Sends the callback; returns true once PayLink answered 2xx. Blocks while retrying. */
    public boolean send(String callbackUrl, TopUpCallback callback) {
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                client.post().uri(callbackUrl)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(TOKEN_HEADER, token)
                        .body(callback)
                        .retrieve()
                        .toBodilessEntity();
                LOG.info("Callback {} for {} delivered to {} (attempt {})", callback.status(),
                        callback.requestId(), callbackUrl, attempt);
                return true;
            } catch (RestClientException e) {
                LOG.warn("Callback for {} to {} failed (attempt {}/{}): {}", callback.requestId(), callbackUrl,
                        attempt, maxAttempts, e.getMessage());
                if (attempt < maxAttempts) {
                    Delays.sleep(retryDelayMs);
                }
            }
        }
        return false;
    }
}
