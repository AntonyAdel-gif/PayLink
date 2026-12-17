package com.paylink.mock.electroco;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.paylink.mock.common.BehaviourStore;
import com.paylink.mock.common.PaymentLedger;
import com.paylink.mock.common.ReceivedPayment;

/**
 * ElectroCo's business rules, shared by API v1 and v2 (which differ only in format).
 *
 * <p>Payments are confirmed immediately. ElectroCo does not check the amount against the bill.
 * Bills never change, so the demo can be repeated.
 */
@Component
public class ElectroCoBiller {

    /** Default error code in REFUSE mode when none is configured. */
    static final String DEFAULT_REFUSAL_CODE = "PAYMENT_REFUSED";

    private static final Map<String, ElectroCoBill> BILLS = Map.of(
            "1234567890", new ElectroCoBill("1234567890", "Sara Ahmed", new BigDecimal("350.00"),
                    "EC-BILL-2026-12-0001", LocalDate.of(2026, 12, 31)),
            "2345678901", new ElectroCoBill("2345678901", "Omar Hassan", new BigDecimal("120.50"),
                    "EC-BILL-2026-12-0002", LocalDate.of(2026, 12, 31)),
            "3456789012", new ElectroCoBill("3456789012", "Mona Ali", new BigDecimal("1250.75"),
                    "EC-BILL-2026-12-0003", LocalDate.of(2026, 12, 31)));

    private final BehaviourStore behaviour;
    private final PaymentLedger ledger;

    public ElectroCoBiller(BehaviourStore behaviour, PaymentLedger ledger) {
        this.behaviour = behaviour;
        this.ledger = ledger;
    }

    public ElectroCoBill inquire(String meterNumber) {
        checkAvailable();
        return Optional.ofNullable(BILLS.get(meterNumber))
                .orElseThrow(() -> new ElectroCoException(ElectroCoError.METER_NOT_FOUND,
                        "No meter " + meterNumber));
    }

    /** Pays a bill. The same reference sent again returns the first answer (nothing is paid twice). */
    public ReceivedPayment pay(String reference, String meterNumber, BigDecimal amount) {
        checkAvailable();
        if (reference == null || reference.isBlank()) {
            throw new ElectroCoException(ElectroCoError.INVALID_REQUEST, "reference is required");
        }
        if (!BILLS.containsKey(meterNumber)) {
            throw new ElectroCoException(ElectroCoError.METER_NOT_FOUND, "No meter " + meterNumber);
        }
        if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
            throw new ElectroCoException(ElectroCoError.INVALID_AMOUNT, "amount must be positive with 2 decimals");
        }
        return ledger.recordOnce(reference, ref -> decide(ref, meterNumber, amount));
    }

    public ReceivedPayment status(String reference) {
        checkAvailable();
        return ledger.find(reference)
                .orElseThrow(() -> new ElectroCoException(ElectroCoError.PAYMENT_NOT_FOUND,
                        "ElectroCo never received payment " + reference));
    }

    private ReceivedPayment decide(String reference, String meterNumber, BigDecimal amount) {
        if (behaviour.refusesPayments()) {
            String code = behaviour.get().errorCode() == null ? DEFAULT_REFUSAL_CODE : behaviour.get().errorCode();
            return new ReceivedPayment(reference, null, meterNumber, amount, ReceivedPayment.Status.REFUSED,
                    ledger.now(), code);
        }
        return new ReceivedPayment(reference, ledger.nextBillerReference("EC"), meterNumber,
                amount.setScale(2), ReceivedPayment.Status.PAID, ledger.now(), null);
    }

    /** DOWN answers at once; SLOW waits before answering. */
    private void checkAvailable() {
        if (behaviour.isDown()) {
            throw new ElectroCoException(ElectroCoError.SERVICE_UNAVAILABLE, "ElectroCo is down for maintenance");
        }
        behaviour.delayIfSlow();
    }

    /** The refusal message configured in REFUSE mode, or a default. */
    public String refusalMessage() {
        String message = behaviour.get().errorMessage();
        return message == null ? "Payment refused by ElectroCo" : message;
    }
}
