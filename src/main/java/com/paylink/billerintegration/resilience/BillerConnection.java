package com.paylink.billerintegration.resilience;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.function.Function;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * One biller's HTTP connection with its own timeout and bulkhead (Availability NFR: one slow biller must not
 * block payments to the others). Every adapter owns one and makes every call through {@link #call(Function)}.
 *
 * <p>The timeout covers the whole call, from sending the request to reading the full answer. The bulkhead
 * does not queue: when the biller already has {@code maxConcurrentCalls} calls open, the next one fails at
 * once with {@link BulkheadFullException} instead of waiting behind a slow biller.
 */
public final class BillerConnection {

    private static final Duration MAX_CONNECT_TIMEOUT = Duration.ofSeconds(5);

    private final ConnectionSettings settings;
    private final RestClient client;
    private final Semaphore openCalls;

    public BillerConnection(ConnectionSettings settings) {
        this.settings = settings;
        Duration connectTimeout = settings.timeout().compareTo(MAX_CONNECT_TIMEOUT) < 0
                ? settings.timeout() : MAX_CONNECT_TIMEOUT;
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(settings.timeout());
        this.client = RestClient.builder()
                .baseUrl(settings.baseUrl())
                .requestFactory(factory)
                .build();
        this.openCalls = new Semaphore(settings.maxConcurrentCalls());
    }

    public ConnectionSettings settings() {
        return settings;
    }

    /**
     * Runs one call to the biller inside the bulkhead, giving it this biller's client.
     *
     * @throws BulkheadFullException if the biller already has its maximum number of calls open
     */
    public <T> T call(Function<RestClient, T> call) {
        if (!openCalls.tryAcquire()) {
            throw new BulkheadFullException(settings.billerCode(), settings.maxConcurrentCalls());
        }
        try {
            return call.apply(client);
        } finally {
            openCalls.release();
        }
    }

    /** Calls open right now (for tests and diagnostics). */
    public int openCalls() {
        return settings.maxConcurrentCalls() - openCalls.availablePermits();
    }
}
