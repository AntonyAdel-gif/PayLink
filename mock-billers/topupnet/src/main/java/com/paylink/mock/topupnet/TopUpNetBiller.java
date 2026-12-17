package com.paylink.mock.topupnet;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.paylink.mock.common.BehaviourStore;
import com.paylink.mock.common.Delays;
import com.paylink.mock.common.PaymentLedger;
import com.paylink.mock.common.ReceivedPayment;

/**
 * TopUpNet's rules. A top-up is ACCEPTED at once; its final result (SUCCESS or FAILED) is decided and
 * POSTed to the callback URL after the callback delay. The same requestId sent again is not topped up twice.
 */
@Component
public class TopUpNetBiller implements DisposableBean {

    /** Egyptian mobile numbers: 010, 011, 012 or 015 followed by 8 digits. */
    private static final Pattern MSISDN = Pattern.compile("^01[0125]\\d{8}$");
    private static final int HTTP_BAD_REQUEST = 400;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_UNAVAILABLE = 503;

    private final BehaviourStore behaviour;
    private final PaymentLedger ledger;
    private final CallbackSettings settings;
    private final CallbackSender sender;
    private final String defaultCallbackUrl;
    private final long callbackDelayMs;
    private final long duplicateGapMs;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(4);

    public TopUpNetBiller(BehaviourStore behaviour, PaymentLedger ledger, CallbackSettings settings,
                          CallbackSender sender,
                          @Value("${topupnet.default-callback-url}") String defaultCallbackUrl,
                          @Value("${topupnet.callback-delay-ms}") long callbackDelayMs,
                          @Value("${topupnet.duplicate-gap-ms}") long duplicateGapMs) {
        this.behaviour = behaviour;
        this.ledger = ledger;
        this.settings = settings;
        this.sender = sender;
        this.defaultCallbackUrl = defaultCallbackUrl;
        this.callbackDelayMs = callbackDelayMs;
        this.duplicateGapMs = duplicateGapMs;
    }

    /** Accepts a top-up (or returns the earlier answer for a repeated requestId). */
    public ReceivedPayment accept(String requestId, String msisdn, BigDecimal amount, String callbackUrl) {
        checkAvailable();
        if (requestId == null || requestId.isBlank()) {
            throw new TopUpNetException(HTTP_BAD_REQUEST, "MISSING_REQUEST_ID", "requestId is required");
        }
        if (msisdn == null || !MSISDN.matcher(msisdn).matches()) {
            throw new TopUpNetException(HTTP_BAD_REQUEST, "INVALID_MSISDN", "msisdn must be an Egyptian mobile number");
        }
        if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
            throw new TopUpNetException(HTTP_BAD_REQUEST, "INVALID_AMOUNT", "amount must be positive with 2 decimals");
        }
        boolean[] isNew = {false};
        ReceivedPayment payment = ledger.recordOnce(requestId, ref -> {
            isNew[0] = true;
            return decide(ref, msisdn, amount);
        });
        if (isNew[0] && payment.status() == ReceivedPayment.Status.PENDING) {
            scheduleResult(payment, callbackUrl == null || callbackUrl.isBlank() ? defaultCallbackUrl : callbackUrl);
        }
        return payment;
    }

    public ReceivedPayment status(String requestId) {
        checkAvailable();
        return ledger.find(requestId)
                .orElseThrow(() -> new TopUpNetException(HTTP_NOT_FOUND, "REQUEST_NOT_FOUND",
                        "TopUpNet never received request " + requestId));
    }

    private ReceivedPayment decide(String requestId, String msisdn, BigDecimal amount) {
        if (behaviour.refusesPayments()) {
            String code = Optional.ofNullable(behaviour.get().errorCode()).orElse("REJECTED_BY_OPERATOR");
            return new ReceivedPayment(requestId, null, msisdn, amount.setScale(2), ReceivedPayment.Status.REFUSED,
                    ledger.now(), code);
        }
        return new ReceivedPayment(requestId, ledger.nextBillerReference("TUN"), msisdn, amount.setScale(2),
                ReceivedPayment.Status.PENDING, ledger.now(), null);
    }

    /** Takes the callback settings now, so changing them later only affects the next top-ups. */
    private void scheduleResult(ReceivedPayment payment, String callbackUrl) {
        CallbackSettings.Settings plan = settings.get();
        long delay = plan.delayMs() == null ? callbackDelayMs : plan.delayMs();
        scheduler.schedule(() -> complete(payment, plan, callbackUrl), delay, TimeUnit.MILLISECONDS);
    }

    private void complete(ReceivedPayment payment, CallbackSettings.Settings plan, String callbackUrl) {
        boolean success = plan.outcome() == CallbackSettings.Outcome.SUCCESS;
        ReceivedPayment done = ledger.updateOutcome(payment.paymentReference(),
                success ? ReceivedPayment.Status.PAID : ReceivedPayment.Status.FAILED,
                success ? null : plan.failureCode());
        if (done == null || plan.suppress()) {
            return;
        }
        TopUpCallback callback = new TopUpCallback(done.paymentReference(), done.billerReference(),
                success ? "SUCCESS" : "FAILED", done.account(), done.amount(), done.errorCode(), Instant.now());
        sender.send(callbackUrl, callback);
        if (plan.duplicate()) {
            Delays.sleep(duplicateGapMs);
            sender.send(callbackUrl, callback);
        }
    }

    private void checkAvailable() {
        if (behaviour.isDown()) {
            throw new TopUpNetException(HTTP_UNAVAILABLE, "SERVICE_UNAVAILABLE", "TopUpNet is down");
        }
        behaviour.delayIfSlow();
    }

    @Override
    public void destroy() {
        scheduler.shutdownNow();
    }
}
