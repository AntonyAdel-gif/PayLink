package com.paylink.payment.application;

import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.paylink.catalog.port.in.GetServiceDetailsUseCase;
import com.paylink.catalog.port.in.dto.ServiceView;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.fees.port.in.CalculateFeeUseCase;
import com.paylink.fees.port.in.dto.FeeQuery;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentOrder;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.in.InquireBillUseCase;
import com.paylink.payment.port.in.PayBillUseCase;
import com.paylink.payment.port.in.SearchPaymentUseCase;
import com.paylink.payment.port.in.dto.InquireBillCommand;
import com.paylink.payment.port.in.dto.PayBillCommand;
import com.paylink.payment.port.in.dto.PaymentDetailsView;
import com.paylink.payment.port.in.dto.PaymentResult;
import com.paylink.payment.port.in.dto.QuoteView;
import com.paylink.payment.port.out.DuplicatePaymentException;
import com.paylink.payment.port.out.PaymentRepository;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerGatewayProvider;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;

/**
 * Bill inquiry (FR-8), paying a bill (FR-9 to FR-13) and payment search (FR-20).
 *
 * <p>A payment runs in two transactions with the biller call between them, so no database lock is held while
 * the biller answers (up to 10 seconds): {@link PaymentInitiation} (TX-1: checks and hold), the biller call,
 * then {@link PaymentCompletionService} (TX-2: apply the answer).
 *
 * <p>Idempotency (FR-10, hard case 1): the payer and the {@code Idempotency-Key} identify a payment. A repeated
 * key returns the existing payment's result and moves no money. Two identical requests at the same moment are
 * stopped by the unique key in the database.
 */
@Service
public class PaymentService implements PayBillUseCase, InquireBillUseCase, SearchPaymentUseCase {

    static final int MAX_KEY_LENGTH = 100;

    private final PaymentRepository payments;
    private final GetServiceDetailsUseCase catalog;
    private final CalculateFeeUseCase fees;
    private final BillerGatewayProvider billers;
    private final PaymentInitiation initiation;
    private final PaymentCompletionService completion;

    public PaymentService(PaymentRepository payments, GetServiceDetailsUseCase catalog, CalculateFeeUseCase fees,
            BillerGatewayProvider billers, PaymentInitiation initiation, PaymentCompletionService completion) {
        this.payments = payments;
        this.catalog = catalog;
        this.fees = fees;
        this.billers = billers;
        this.initiation = initiation;
        this.completion = completion;
    }

    @Override
    public QuoteView inquire(InquireBillCommand command) {
        ServiceView service = catalog.getService(command.serviceId());
        BillerInput.requireActive(service);
        String accountRef = BillerInput.accountRef(service, command.fields());
        BillerGateway gateway = billers.forBiller(service.billerCode());
        BillInfo bill = gateway.inquire(new BillInquiryRequest(service.billerCode(), command.fields()));
        Money fee = fees.calculateFee(new FeeQuery(service.id(), service.billerId(), bill.amountDue(), null));
        String shownRef = bill.accountRef() != null ? bill.accountRef() : accountRef;
        return new QuoteView(service.id(), service.billerCode(), shownRef, bill.customerName(), bill.amountDue(), fee,
                bill.amountDue().add(fee));
    }

    @Override
    public PaymentResult pay(PayBillCommand command, String idempotencyKey) {
        String key = requireKey(idempotencyKey);
        Optional<Payment> existing = payments.findByPayerAndIdempotencyKey(command.payerUserId(), key);
        if (existing.isPresent()) {
            return replay(existing.get(), command);
        }
        ServiceView service = catalog.getService(command.serviceId());
        BillerInput.requireActive(service);
        BillerGateway gateway = billers.forBiller(service.billerCode());

        Payment payment;
        try {
            payment = initiation.start(command, key, service);
        } catch (DuplicatePaymentException ex) {
            Payment first = payments.findByPayerAndIdempotencyKey(command.payerUserId(), key).orElseThrow(() -> ex);
            return replay(first, command);
        }
        if (payment.getStatus() != PaymentStatus.SENT_TO_BILLER) {
            return PaymentViews.result(payment, false);
        }
        PaymentOrder order = payment.getOrder();
        BillerResult answer = BillerCalls.pay(gateway, new BillerPaymentRequest(order.reference(),
                order.billerCode(), order.accountRef(), order.fields(), order.amount()));
        return PaymentViews.result(completion.applyPaymentAnswer(order.reference(), answer), false);
    }

    @Override
    public Optional<PaymentDetailsView> findByReference(String reference) {
        if (reference == null || reference.isBlank()) {
            return Optional.empty();
        }
        return payments.findByReference(reference.strip()).map(PaymentViews::details);
    }

    /** The same key again returns the first result; a key reused for a different payment is refused. */
    private static PaymentResult replay(Payment payment, PayBillCommand command) {
        PaymentOrder order = payment.getOrder();
        boolean samePayment = order.serviceId().equals(command.serviceId())
                && order.amount().equals(command.amount())
                && sameFields(order.fields(), command.fields());
        if (!samePayment) {
            throw new DomainException("IDEMPOTENCY_KEY_REUSED",
                    "This idempotency key was already used for a different payment");
        }
        return PaymentViews.result(payment, true);
    }

    private static boolean sameFields(Map<String, String> saved, Map<String, String> requested) {
        return saved.equals(requested);
    }

    private static String requireKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new DomainException("IDEMPOTENCY_KEY_REQUIRED", "The Idempotency-Key header is required");
        }
        String key = idempotencyKey.strip();
        if (key.length() > MAX_KEY_LENGTH) {
            throw new DomainException("IDEMPOTENCY_KEY_TOO_LONG",
                    "The Idempotency-Key must be at most " + MAX_KEY_LENGTH + " characters");
        }
        return key;
    }
}
