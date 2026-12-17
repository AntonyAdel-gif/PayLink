package com.paylink.billerintegration.resilience;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

import com.paylink.billerintegration.StubBiller;

class BillerConnectionTest {

    @Test
    void fullBulkheadTurnsTheNextCallAwayAtOnce() throws Exception {
        BillerConnection connection = new BillerConnection(
                new ConnectionSettings("SLOWCO", "http://unused", Duration.ofSeconds(5), 1));
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<String> first = executor.submit(() -> connection.call(client -> {
                inside.countDown();
                await(release);
                return "done";
            }));
            assertThat(inside.await(2, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> connection.call(client -> "second"))
                    .isInstanceOf(BulkheadFullException.class)
                    .hasMessageContaining("SLOWCO");

            release.countDown();
            assertThat(first.get(2, TimeUnit.SECONDS)).isEqualTo("done");
            assertThat(connection.openCalls()).isZero();
            String third = connection.call(client -> "third");
            assertThat(third).isEqualTo("third");
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void wholeCallIsCutOffAtTheTimeout() throws IOException {
        try (StubBiller stub = new StubBiller()) {
            stub.reply("GET", "/slow", new StubBiller.Reply(200, "text/plain", "late", 3000));
            BillerConnection connection = new BillerConnection(
                    new ConnectionSettings("SLOWCO", stub.baseUrl(), Duration.ofMillis(500), 5));

            long start = System.nanoTime();
            assertThatThrownBy(() -> connection.call(client -> client.get().uri("/slow")
                    .exchange(HttpAnswer::read)))
                    .isInstanceOf(ResourceAccessException.class);

            assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(2500);
            assertThat(connection.openCalls()).isZero();
        }
    }

    @Test
    void settingsAreChecked() {
        assertThatThrownBy(() -> new ConnectionSettings("X", "", Duration.ofSeconds(1), 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConnectionSettings("X", "http://x", Duration.ZERO, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConnectionSettings("X", "http://x", Duration.ofSeconds(1), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new ConnectionSettings("X", "http://x/", Duration.ofSeconds(1), 1).baseUrl())
                .isEqualTo("http://x");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
