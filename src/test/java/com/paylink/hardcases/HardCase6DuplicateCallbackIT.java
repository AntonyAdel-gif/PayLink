package com.paylink.hardcases;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.paylink.common.domain.Money;
import com.paylink.payment.port.in.HandleBillerCallbackUseCase;
import com.paylink.payment.port.in.dto.BillerCallbackCommand;
import com.paylink.payment.port.in.dto.CallbackOutcome;
import com.paylink.payment.port.in.dto.CallbackResult;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.out.biller.BillerResult;
import com.paylink.wallet.port.in.dto.AccountView;

/**
 * Hard case 6 (FR-14): TopUpNet calls the callback twice with "success". The payment completes once, the money is
 * charged once, one completion event and one SMS go out, and the second callback is ignored and logged.
 *
 * <p>The callback is sent the way TopUpNetCallbackController sends it (callbackId = transactionId:status), once
 * after the other and once at the same moment, which the payment row lock must handle.
 */
@ExtendWith(OutputCaptureExtension.class)
class HardCase6DuplicateCallbackIT extends HardCaseTestBase {

    /** The seeded TopUpNet mobile top-up service (V5): field phoneNumber, fee 1.5% (minimum 1.00). */
    private static final UUID MOBILE = UUID.fromString("22222222-0000-0000-0000-000000000003");

    @Autowired
    HandleBillerCallbackUseCase callbacks;

    @Test
    void theSecondSuccessCallbackIsIgnoredAndLogged(CapturedOutput log) {
        AccountView mona = customerWith("1000.00");
        PaymentResult accepted = topUp(mona, "HC6-1", "TUN-000601");

        CallbackResult first = callbacks.handle(success(accepted, "TUN-000601"));
        CallbackResult second = callbacks.handle(success(accepted, "TUN-000601"));

        assertThat(first).isEqualTo(CallbackResult.PROCESSED);
        assertThat(second).isEqualTo(CallbackResult.DUPLICATE_IGNORED);
        assertThat(log.getAll()).contains("Duplicate callback TUN-000601:SUCCESS for payment "
                + accepted.reference() + " ignored");
        assertCompletedOnce(mona, accepted);
    }

    @Test
    void twoSuccessCallbacksAtTheSameMomentCompleteThePaymentOnce() throws Exception {
        AccountView omar = customerWith("1000.00");
        PaymentResult accepted = topUp(omar, "HC6-2", "TUN-000602");
        Callable<CallbackResult> callback = () -> callbacks.handle(success(accepted, "TUN-000602"));

        List<CallbackResult> results = atTheSameMoment(List.of(callback, callback));

        assertThat(results).containsExactlyInAnyOrder(CallbackResult.PROCESSED, CallbackResult.DUPLICATE_IGNORED);
        assertCompletedOnce(omar, accepted);
    }

    /** TopUpNet answers "accepted" first: the money stays held until the callback. */
    private PaymentResult topUp(AccountView payer, String key, String transactionId) {
        BILLER.answer = BillerResult.accepted(transactionId);
        PaymentResult accepted = pay(payer, MOBILE, Map.of("phoneNumber", "01012345678"), "100.00", key);
        assertThat(accepted.status()).isEqualTo("SENT_TO_BILLER");
        assertThat(held(payer)).isEqualTo(Money.egp("101.50"));
        return accepted;
    }

    private void assertCompletedOnce(AccountView payer, PaymentResult payment) {
        assertThat(paymentStatus(payment.reference())).isEqualTo("COMPLETED");
        // charged once: 100.00 + 1.50 fee, nothing left on hold
        assertThat(available(payer)).isEqualTo(Money.egp("898.50"));
        assertThat(held(payer)).isEqualTo(Money.egp("0.00"));
        assertThat(jdbc.queryForObject("select count(*) from payment.outbox_events"
                + " where event_type = 'PaymentCompleted' and payload like ?", Integer.class,
                "%" + payment.reference() + "%")).isEqualTo(1);
        assertThat(smsBodies(payment.reference(), 1)).singleElement().asString().contains("is complete");
        assertThat(jdbc.queryForObject("select count(*) from payment.biller_callbacks where payment_reference = ?",
                Integer.class, payment.reference())).isEqualTo(1);
    }

    private static BillerCallbackCommand success(PaymentResult payment, String transactionId) {
        return new BillerCallbackCommand("TOPUPNET", transactionId + ":SUCCESS", payment.reference(),
                CallbackOutcome.SUCCESS, transactionId, null, null);
    }
}
