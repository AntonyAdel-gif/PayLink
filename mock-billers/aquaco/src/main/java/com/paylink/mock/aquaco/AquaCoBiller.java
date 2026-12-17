package com.paylink.mock.aquaco;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.paylink.mock.common.BehaviourMode;
import com.paylink.mock.common.BehaviourStore;
import com.paylink.mock.common.Delays;
import com.paylink.mock.common.PaymentLedger;
import com.paylink.mock.common.ReceivedPayment;

/** AquaCo's business rules. Bills never change, so the demo can be repeated. */
@Component
public class AquaCoBiller {

    private static final Map<String, Bill> BILLS = Map.of(
            "AQ-100200", new Bill("AQ-100200", "Karim Mostafa", new BigDecimal("85.40"), "AQ-INV-77001",
                    LocalDate.of(2026, 12, 28)),
            "AQ-100201", new Bill("AQ-100201", "Nour Samir", new BigDecimal("212.00"), "AQ-INV-77002",
                    LocalDate.of(2026, 12, 28)),
            "AQ-100202", new Bill("AQ-100202", "Youssef Adel", new BigDecimal("47.25"), "AQ-INV-77003",
                    LocalDate.of(2026, 12, 28)));

    private final BehaviourStore behaviour;
    private final PaymentLedger ledger;
    private final long minDelayMs;
    private final long maxDelayMs;

    public AquaCoBiller(BehaviourStore behaviour, PaymentLedger ledger,
                        @Value("${aquaco.min-delay-ms}") long minDelayMs,
                        @Value("${aquaco.max-delay-ms}") long maxDelayMs) {
        this.behaviour = behaviour;
        this.ledger = ledger;
        this.minDelayMs = minDelayMs;
        this.maxDelayMs = maxDelayMs;
    }

    /** An AquaCo water bill. Amounts in Egyptian pounds. */
    public record Bill(String accountNo, String subscriberName, BigDecimal outstandingAmount, String invoiceRef,
                       LocalDate dueDate) {
    }

    /** Waits like the real AquaCo (2-4 s), or the SLOW delay; fails at once when DOWN. */
    void simulateLatency() {
        if (behaviour.isDown()) {
            throw new AquaCoFault("Server", AquaCoErrorCode.E900, "AquaCo billing system is unavailable");
        }
        if (behaviour.get().is(BehaviourMode.SLOW)) {
            Delays.sleep(behaviour.get().delayMs());
        } else {
            Delays.sleepBetween(minDelayMs, maxDelayMs);
        }
    }

    Optional<Bill> bill(String accountNo) {
        return Optional.ofNullable(BILLS.get(accountNo));
    }

    /**
     * Pays a bill. Returns the recorded payment, or a refusal code for E101/E102/E103.
     * The same transaction id sent again returns the first answer.
     */
    PayResult pay(String transactionId, String accountNo, BigDecimal amount) {
        Optional<ReceivedPayment> earlier = ledger.find(transactionId);
        if (earlier.isPresent()) {
            return new PayResult(earlier.get(), null);
        }
        Bill bill = BILLS.get(accountNo);
        if (bill == null) {
            return new PayResult(null, AquaCoErrorCode.E101);
        }
        if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
            return new PayResult(null, AquaCoErrorCode.E103);
        }
        if (amount.compareTo(bill.outstandingAmount()) > 0) {
            return new PayResult(null, AquaCoErrorCode.E102);
        }
        ReceivedPayment payment = ledger.recordOnce(transactionId, ref -> decide(ref, accountNo, amount));
        return new PayResult(payment, null);
    }

    Optional<ReceivedPayment> status(String transactionId) {
        return ledger.find(transactionId);
    }

    private ReceivedPayment decide(String transactionId, String accountNo, BigDecimal amount) {
        if (behaviour.refusesPayments()) {
            String code = behaviour.get().errorCode() == null ? AquaCoErrorCode.E999.name()
                    : behaviour.get().errorCode();
            return new ReceivedPayment(transactionId, null, accountNo, amount.setScale(2),
                    ReceivedPayment.Status.REFUSED, ledger.now(), code);
        }
        return new ReceivedPayment(transactionId, ledger.nextBillerReference("AQC"), accountNo,
                amount.setScale(2), ReceivedPayment.Status.PAID, ledger.now(), null);
    }

    /** Either a recorded payment (paid or refused) or a validation error that was not recorded. */
    record PayResult(ReceivedPayment payment, AquaCoErrorCode validationError) {
    }
}
