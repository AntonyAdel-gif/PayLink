package com.paylink.hardcases;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mssqlserver.MSSQLServerContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import com.paylink.common.domain.Money;
import com.paylink.notifications.port.out.NotificationSender;
import com.paylink.payment.port.in.PayBillUseCase;
import com.paylink.payment.port.in.dto.PayBillCommand;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerGatewayProvider;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;
import com.paylink.wallet.port.in.GetWalletBalanceUseCase;
import com.paylink.wallet.port.in.RegisterCustomerUseCase;
import com.paylink.wallet.port.in.TopUpWalletUseCase;
import com.paylink.wallet.port.in.dto.AccountView;
import com.paylink.wallet.port.in.dto.RegisterCustomerCommand;
import com.paylink.wallet.port.in.dto.TopUpCommand;
import com.paylink.wallet.port.in.dto.TopUpSource;

/**
 * Runs the whole application against real SQL Server and RabbitMQ containers, so the hard cases are tested with
 * the real transactions, row locks and unique keys. Skipped when Docker is not available.
 *
 * <p>The containers start once and are shared by every hard-case test class (Testcontainers removes them when the
 * JVM ends). Only the biller is replaced, by {@link FakeBiller}, so a test decides what the biller answers. A test
 * that needs a real Biller Integration adapter (its HTTP call, timeout and error codes) forwards the fake to it;
 * the ElectroCo and AquaCo adapters then call {@link #BILLER_HTTP} instead of the mock billers.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(HardCaseTestBase.FakeBillerConfig.class)
abstract class HardCaseTestBase {

    /** The seeded ElectroCo electricity service (V5): minimum 5.00, maximum 10,000.00, field meterNumber. */
    static final UUID ELECTRICITY = UUID.fromString("22222222-0000-0000-0000-000000000001");

    static final MSSQLServerContainer SQL_SERVER = new MSSQLServerContainer(
            "mcr.microsoft.com/mssql/server:2022-latest").acceptLicense();
    static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4-management");
    static final FakeBiller BILLER = new FakeBiller();
    static final StubBillerHttp BILLER_HTTP = new StubBillerHttp();
    static final Path SETTLEMENT_FILES = newFolder("paylink-settlement-files");
    static final Duration WAIT = Duration.ofSeconds(30);

    @Autowired
    PayBillUseCase payBill;

    @Autowired
    RegisterCustomerUseCase register;

    @Autowired
    TopUpWalletUseCase topUp;

    @Autowired
    GetWalletBalanceUseCase balances;

    @Autowired
    JdbcTemplate jdbc;

    /** The mock SMS provider, wrapped so a test can make it fail (hard case 5); reset after every test. */
    @MockitoSpyBean(name = "mockSmsSender")
    NotificationSender sms;

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry registry) {
        startOnce();
        registry.add("spring.datasource.url", SQL_SERVER::getJdbcUrl);
        registry.add("spring.datasource.username", SQL_SERVER::getUsername);
        registry.add("spring.datasource.password", SQL_SERVER::getPassword);
        registry.add("spring.rabbitmq.host", RABBITMQ::getHost);
        registry.add("spring.rabbitmq.port", RABBITMQ::getAmqpPort);
        registry.add("spring.rabbitmq.username", RABBITMQ::getAdminUsername);
        registry.add("spring.rabbitmq.password", RABBITMQ::getAdminPassword);
        registry.add("paylink.outbox.relay-interval-ms", () -> "200");
        registry.add("paylink.notifications.retry-interval-ms", () -> "200");
        registry.add("paylink.billers.electroco.base-url", BILLER_HTTP::baseUrl);
        registry.add("paylink.billers.aquaco.base-url", BILLER_HTTP::baseUrl);
        registry.add("paylink.reconciliation.settlement-dir", SETTLEMENT_FILES::toString);
    }

    private static synchronized void startOnce() {
        if (!SQL_SERVER.isRunning()) {
            SQL_SERVER.start();
        }
        if (!RABBITMQ.isRunning()) {
            RABBITMQ.start();
        }
    }

    @BeforeEach
    void resetBiller() {
        BILLER.answer = BillerResult.paid("ELC-OK");
        BILLER.forward = null;
        BILLER_HTTP.reset();
    }

    /** A new customer whose wallet holds {@code amount}; a fresh one per test, so tests never share money. */
    AccountView customerWith(String amount) {
        String phone = "010" + (10_000_000 + ThreadLocalRandom.current().nextInt(89_999_999));
        AccountView customer = register.register(new RegisterCustomerCommand("Hard Case", phone));
        topUp.topUp(new TopUpCommand(customer.walletId(), Money.egp(amount), TopUpSource.CARD, customer.userId(),
                "4111111111111111"));
        return customer;
    }

    PaymentResult pay(AccountView payer, String amount, String idempotencyKey) {
        return payBill.pay(new PayBillCommand(payer.userId(), ELECTRICITY, Map.of("meterNumber", "12345678"),
                Money.egp(amount)), idempotencyKey);
    }

    PaymentResult pay(AccountView payer, UUID serviceId, Map<String, String> fields, String amount,
            String idempotencyKey) {
        return payBill.pay(new PayBillCommand(payer.userId(), serviceId, fields, Money.egp(amount)), idempotencyKey);
    }

    Money available(AccountView account) {
        return balances.getBalance(account.walletId()).available();
    }

    Money held(AccountView account) {
        return balances.getBalance(account.walletId()).held();
    }

    String paymentStatus(String reference) {
        return jdbc.queryForObject("select status from payment.payments where reference = ?", String.class,
                reference);
    }

    /** The payment's SMS texts, oldest first, once Notifications has created {@code count} of them (via RabbitMQ). */
    List<String> smsBodies(String reference, int count) {
        String sql = "select body from notify.notifications where payment_reference = ? and channel = 'SMS'"
                + " order by created_at";
        eventually(() -> jdbc.queryForList(sql, String.class, reference).size() >= count);
        return jdbc.queryForList(sql, String.class, reference);
    }

    /** Waits for something another thread or module does (RabbitMQ consumers, scheduled jobs). */
    static void eventually(Supplier<Boolean> condition) {
        Instant deadline = Instant.now().plus(WAIT);
        while (Instant.now().isBefore(deadline)) {
            if (Boolean.TRUE.equals(condition.get())) {
                return;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new AssertionError("condition not met within " + WAIT.toSeconds() + " s");
    }

    int paymentsOf(AccountView payer) {
        return jdbc.queryForObject("select count(*) from payment.payments where payer_user_id = ?", Integer.class,
                payer.userId());
    }

    /** Runs every task at the same moment (all threads wait at a start line) and returns their results. */
    static <T> List<T> atTheSameMoment(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.call();
                }));
            }
            ready.await(10, TimeUnit.SECONDS);
            go.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(60, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private static Path newFolder(String prefix) {
        try {
            return Files.createTempDirectory(prefix);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Replaces Biller Integration's adapters for these tests. */
    @TestConfiguration
    static class FakeBillerConfig {

        @Bean
        @Primary
        BillerGatewayProvider fakeBillers() {
            return code -> BILLER;
        }
    }

    /**
     * Answers what the test sets, after a short delay like a real biller; or, when {@code forward} is set, lets a
     * real Biller Integration adapter answer.
     */
    static final class FakeBiller implements BillerGateway {

        volatile BillerResult answer = BillerResult.paid("ELC-OK");
        volatile BillerGateway forward;

        @Override
        public String billerCode() {
            return "ELECTROCO";
        }

        @Override
        public BillInfo inquire(BillInquiryRequest request) {
            return new BillInfo("12345678", "Hard Case", Money.egp("350.00"), "B-1");
        }

        @Override
        public BillerResult pay(BillerPaymentRequest request) {
            BillerGateway real = forward;
            if (real != null) {
                return real.pay(request);
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return answer;
        }

        @Override
        public BillerResult queryStatus(String paymentReference) {
            BillerGateway real = forward;
            return real != null ? real.queryStatus(paymentReference) : BillerResult.timeout();
        }
    }
}
