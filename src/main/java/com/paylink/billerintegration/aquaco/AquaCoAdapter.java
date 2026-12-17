package com.paylink.billerintegration.aquaco;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import com.paylink.billerintegration.BillerIntegrationProperties;
import com.paylink.billerintegration.resilience.BillerConnection;
import com.paylink.billerintegration.resilience.BulkheadFullException;
import com.paylink.billerintegration.resilience.HttpAnswer;
import com.paylink.common.domain.Money;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryException;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;

/**
 * AquaCo adapter (Adapter pattern): translates PayLink's biller port to AquaCo's SOAP-style XML API and
 * AquaCo's own result codes (see {@link AquaCoErrorCodes}).
 *
 * <p>AquaCo takes 2 to 4 seconds per call, inside the 10-second timeout. A refusal (any result code other
 * than A000, e.g. E102 for an amount above the bill) is a REFUSED result; a SOAP Fault for "down" (E900) or
 * "could not read the request" (E200) is REFUSED too, because AquaCo did not take the payment. A timeout or
 * any other unreadable answer is TIMEOUT, so the payment becomes Unknown and is re-queried.
 */
@Component
public class AquaCoAdapter implements BillerGateway {

    public static final String CODE = "AQUACO";
    private static final Logger LOG = LoggerFactory.getLogger(AquaCoAdapter.class);
    private static final String ENDPOINT = "/soap/billing";
    private static final String ACCOUNT_FIELD = "accountNumber";
    private static final String RESULT_CODE = "ResultCode";
    private static final String RESULT_MESSAGE = "ResultMessage";
    private static final String ERROR_CODE = "ErrorCode";
    private static final String TRANSACTION_ID = "TransactionId";
    private static final String ACCOUNT_NO = "AccountNo";
    private static final String COMPLETED = "COMPLETED";
    private static final String MALFORMED_REQUEST = "E200";

    private final BillerConnection connection;

    public AquaCoAdapter(BillerIntegrationProperties properties) {
        BillerIntegrationProperties.AquaCo settings = properties.aquaco();
        this.connection = new BillerConnection(properties.connection(CODE, settings.baseUrl(), settings.timeout(),
                settings.maxConcurrentCalls()));
    }

    @Override
    public String billerCode() {
        return CODE;
    }

    @Override
    public BillInfo inquire(BillInquiryRequest request) {
        String accountNo = accountOf(request.fields());
        AquaCoSoap.Answer answer;
        try {
            answer = call("GetBillRequest", Map.of(ACCOUNT_NO, accountNo));
        } catch (RestClientException | BulkheadFullException | AquaCoAnswerException ex) {
            LOG.warn("AquaCo inquiry for {} got no usable answer: {}", accountNo, ex.getMessage());
            throw BillInquiryException.billerUnavailable(CODE);
        }
        if (answer.fault()) {
            LOG.warn("AquaCo inquiry for {} failed: {} {}", accountNo, answer.get(ERROR_CODE),
                    answer.get("faultstring"));
            throw BillInquiryException.billerUnavailable(CODE);
        }
        String code = answer.get(RESULT_CODE);
        if (AquaCoErrorCodes.ACCOUNT_NOT_FOUND.equals(code)) {
            throw BillInquiryException.notFound(CODE, accountNo);
        }
        if (!AquaCoErrorCodes.OK.equals(code)) {
            throw new BillInquiryException("BILL_INQUIRY_REJECTED",
                    AquaCoErrorCodes.message(code, answer.get(RESULT_MESSAGE)) + " (" + code + ")");
        }
        try {
            return new BillInfo(answer.get(ACCOUNT_NO), answer.get("SubscriberName"),
                    Money.egp(answer.get("OutstandingAmount")), answer.get("InvoiceRef"));
        } catch (RuntimeException badAmount) {
            LOG.warn("AquaCo sent an unreadable amount for {}: {}", accountNo, badAmount.getMessage());
            throw BillInquiryException.billerUnavailable(CODE);
        }
    }

    @Override
    public BillerResult pay(BillerPaymentRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put(TRANSACTION_ID, request.paymentReference());
        fields.put(ACCOUNT_NO, request.accountRef());
        fields.put("PaidAmount", request.amount().amount().toPlainString());
        AquaCoSoap.Answer answer;
        try {
            answer = call("PayBillRequest", fields);
        } catch (BulkheadFullException ex) {
            LOG.warn("Payment {} not sent: {}", request.paymentReference(), ex.getMessage());
            return BillerResult.refused("BILLER_BUSY", "AquaCo is busy, the payment was not sent");
        } catch (RestClientException | AquaCoAnswerException ex) {
            LOG.warn("Payment {} to AquaCo got no usable answer: {}", request.paymentReference(), ex.getMessage());
            return BillerResult.timeout();
        }
        if (answer.fault()) {
            return faultResult(request.paymentReference(), answer);
        }
        return paymentResult(answer);
    }

    @Override
    public BillerResult queryStatus(String paymentReference) {
        AquaCoSoap.Answer answer;
        try {
            answer = call("GetPaymentStatusRequest", Map.of(TRANSACTION_ID, paymentReference));
        } catch (RestClientException | BulkheadFullException | AquaCoAnswerException ex) {
            LOG.warn("Re-query of {} at AquaCo got no usable answer: {}", paymentReference, ex.getMessage());
            return BillerResult.timeout();
        }
        if (answer.fault()) {
            LOG.warn("Re-query of {} at AquaCo failed: {}", paymentReference, answer.get(ERROR_CODE));
            return BillerResult.timeout();
        }
        if (AquaCoErrorCodes.TRANSACTION_NOT_FOUND.equals(answer.get(RESULT_CODE))) {
            return BillerResult.refused("NOT_RECEIVED", AquaCoErrorCodes.message(AquaCoErrorCodes.TRANSACTION_NOT_FOUND,
                    null));
        }
        return paymentResult(answer);
    }

    private AquaCoSoap.Answer call(String operation, Map<String, String> fields) {
        String body = AquaCoSoap.request(operation, fields);
        HttpAnswer http = connection.call(client -> client.post()
                .uri(ENDPOINT)
                .contentType(MediaType.TEXT_XML)
                .header("SOAPAction", "\"" + operation.replace("Request", "") + "\"")
                .body(body)
                .exchange(HttpAnswer::read));
        if (http.body() == null || http.body().isBlank()) {
            throw new AquaCoAnswerException("AquaCo answered HTTP " + http.status() + " with no body");
        }
        return AquaCoSoap.parse(http.body());
    }

    private static BillerResult paymentResult(AquaCoSoap.Answer answer) {
        String code = answer.get(RESULT_CODE);
        if (AquaCoErrorCodes.OK.equals(code) && COMPLETED.equals(answer.get("PaymentStatus"))) {
            return BillerResult.paid(answer.get("ConfirmationNo"));
        }
        if (code == null || AquaCoErrorCodes.OK.equals(code)) {
            // A000 without COMPLETED, or no code at all: not an answer PayLink can trust either way
            return BillerResult.timeout();
        }
        return BillerResult.refused(code, AquaCoErrorCodes.message(code, answer.get(RESULT_MESSAGE)));
    }

    /** E900 (down) and E200 (request not understood): AquaCo did not take the payment. Others: unknown. */
    private static BillerResult faultResult(String reference, AquaCoSoap.Answer answer) {
        String code = answer.get(ERROR_CODE);
        if (AquaCoErrorCodes.SYSTEM_UNAVAILABLE.equals(code)) {
            return BillerResult.refused("BILLER_UNAVAILABLE", "AquaCo is unavailable, the payment was not taken");
        }
        if (MALFORMED_REQUEST.equals(code)) {
            LOG.error("AquaCo could not read payment {}: {}", reference, answer.get("faultstring"));
            return BillerResult.refused(code, AquaCoErrorCodes.message(code, answer.get("faultstring")));
        }
        LOG.warn("Payment {} to AquaCo: unexpected fault {} {}", reference, code, answer.get("faultstring"));
        return BillerResult.timeout();
    }

    private static String accountOf(Map<String, String> fields) {
        String account = fields.get(ACCOUNT_FIELD);
        if (account == null || account.isBlank()) {
            account = fields.values().stream().filter(v -> v != null && !v.isBlank()).findFirst()
                    .orElseThrow(() -> new BillInquiryException("MISSING_FIELD", "The account number is required"));
        }
        return account.strip();
    }
}
