package com.paylink.hardcases;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * A tiny HTTP server standing in for a real biller, so a hard case can run the real Biller Integration adapter
 * (its HTTP client, timeout and answer translation). A test says what each path answers and how slowly.
 * Paths without an answer get 404.
 */
final class StubBillerHttp {

    private final HttpServer server;
    private final Map<String, Answer> answers = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> calls = new ConcurrentHashMap<>();
    private final Map<String, Received> lastRequests = new ConcurrentHashMap<>();

    StubBillerHttp() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", this::handle);
        server.start();
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** {@code path} answers {@code status} with {@code body} after {@code delay}. */
    void answer(String path, int status, String contentType, String body, Duration delay) {
        answers.put(path, new Answer(status, contentType, body, delay));
    }

    int callsTo(String path) {
        AtomicInteger count = calls.get(path);
        return count == null ? 0 : count.get();
    }

    /** The last request sent to {@code path}, or null. */
    Received lastRequest(String path) {
        return lastRequests.get(path);
    }

    void reset() {
        answers.clear();
        calls.clear();
        lastRequests.clear();
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        calls.computeIfAbsent(path, p -> new AtomicInteger()).incrementAndGet();
        String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        lastRequests.put(path, new Received(exchange.getRequestMethod(), exchange.getRequestURI().toString(),
                exchange.getRequestHeaders().getFirst("X-ElectroCo-Timestamp"),
                exchange.getRequestHeaders().getFirst("X-ElectroCo-Signature"), requestBody));
        Answer answer = answers.getOrDefault(path, new Answer(404, "application/json", "{}", Duration.ZERO));
        try {
            Thread.sleep(answer.delay().toMillis());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        byte[] body = answer.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", answer.contentType());
        try (OutputStream out = exchange.getResponseBody()) {
            exchange.sendResponseHeaders(answer.status(), body.length);
            out.write(body);
        } catch (IOException ex) {
            // the client gave up waiting (hard case 2): nobody reads this answer
        }
    }

    private record Answer(int status, String contentType, String body, Duration delay) {
    }

    /** What a biller received; the two ElectroCo v2 signing headers are kept (null when absent). */
    record Received(String method, String pathAndQuery, String timestamp, String signature, String body) {
    }
}
