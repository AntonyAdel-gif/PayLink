package com.paylink.mock.aquaco;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Element;

import com.paylink.mock.common.ReceivedPayment;

/**
 * AquaCo's single SOAP endpoint: POST /soap/billing with Content-Type text/xml.
 * The first element in soap:Body picks the operation: GetBillRequest, PayBillRequest or
 * GetPaymentStatusRequest. Examples are in mock-billers/README.md.
 *
 * <p>Business results, including refusals, come back as HTTP 200 with a ResultCode (A000 = OK).
 * A request AquaCo cannot read gets a SOAP Fault (HTTP 500); when AquaCo is DOWN, a Fault with HTTP 503.
 */
@RestController
public class AquaCoSoapController {

    private static final MediaType TEXT_XML = MediaType.parseMediaType("text/xml;charset=UTF-8");
    private static final String RESULT_CODE = "ResultCode";
    private static final String RESULT_MESSAGE = "ResultMessage";
    private static final String TRANSACTION_ID = "TransactionId";
    private static final String ACCOUNT_NO = "AccountNo";

    private final AquaCoBiller biller;

    public AquaCoSoapController(AquaCoBiller biller) {
        this.biller = biller;
    }

    @PostMapping(path = "/soap/billing", consumes = {MediaType.TEXT_XML_VALUE, MediaType.APPLICATION_XML_VALUE,
            "application/soap+xml"})
    public ResponseEntity<String> handle(@RequestBody String xml) {
        Element operation = SoapXml.parseOperation(xml);
        biller.simulateLatency();
        String response = switch (operation.getLocalName()) {
            case "GetBillRequest" -> getBill(operation);
            case "PayBillRequest" -> payBill(operation);
            case "GetPaymentStatusRequest" -> paymentStatus(operation);
            default -> throw new AquaCoFault("Unknown operation " + operation.getLocalName());
        };
        return ResponseEntity.ok().contentType(TEXT_XML).body(response);
    }

    @ExceptionHandler(AquaCoFault.class)
    public ResponseEntity<String> fault(AquaCoFault fault) {
        HttpStatus status = fault.errorCode() == AquaCoErrorCode.E900
                ? HttpStatus.SERVICE_UNAVAILABLE
                : HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status).contentType(TEXT_XML)
                .body(SoapXml.fault(fault.faultCode(), fault.errorCode(), fault.getMessage()));
    }

    private String getBill(Element request) {
        String accountNo = required(request, ACCOUNT_NO);
        Map<String, String> fields = new LinkedHashMap<>();
        Optional<AquaCoBiller.Bill> found = biller.bill(accountNo);
        if (found.isEmpty()) {
            result(fields, AquaCoErrorCode.E101);
            fields.put(ACCOUNT_NO, accountNo);
            return SoapXml.envelope("GetBillResponse", fields);
        }
        AquaCoBiller.Bill bill = found.get();
        result(fields, AquaCoErrorCode.A000);
        fields.put(ACCOUNT_NO, bill.accountNo());
        fields.put("SubscriberName", bill.subscriberName());
        fields.put("OutstandingAmount", bill.outstandingAmount().toPlainString());
        fields.put("InvoiceRef", bill.invoiceRef());
        fields.put("DueDate", bill.dueDate().toString());
        return SoapXml.envelope("GetBillResponse", fields);
    }

    private String payBill(Element request) {
        String transactionId = required(request, TRANSACTION_ID);
        String accountNo = required(request, ACCOUNT_NO);
        BigDecimal amount = amount(required(request, "PaidAmount"));

        AquaCoBiller.PayResult result = biller.pay(transactionId, accountNo, amount);
        Map<String, String> fields = new LinkedHashMap<>();
        if (result.validationError() != null) {
            result(fields, result.validationError());
            fields.put(TRANSACTION_ID, transactionId);
            return SoapXml.envelope("PayBillResponse", fields);
        }
        paymentFields(fields, result.payment());
        return SoapXml.envelope("PayBillResponse", fields);
    }

    private String paymentStatus(Element request) {
        String transactionId = required(request, TRANSACTION_ID);
        Map<String, String> fields = new LinkedHashMap<>();
        Optional<ReceivedPayment> payment = biller.status(transactionId);
        if (payment.isEmpty()) {
            result(fields, AquaCoErrorCode.E104);
            fields.put(TRANSACTION_ID, transactionId);
        } else {
            paymentFields(fields, payment.get());
        }
        return SoapXml.envelope("GetPaymentStatusResponse", fields);
    }

    private static void paymentFields(Map<String, String> fields, ReceivedPayment payment) {
        boolean paid = payment.status() == ReceivedPayment.Status.PAID;
        if (paid) {
            result(fields, AquaCoErrorCode.A000);
        } else {
            fields.put(RESULT_CODE, payment.errorCode());
            fields.put(RESULT_MESSAGE, AquaCoErrorCode.E999.description());
        }
        fields.put(TRANSACTION_ID, payment.paymentReference());
        fields.put("PaymentStatus", paid ? "COMPLETED" : "REJECTED");
        fields.put("ConfirmationNo", payment.billerReference());
        fields.put("PaidAmount", payment.amount().toPlainString());
        fields.put("ProcessedAt", payment.receivedAt().toString());
    }

    private static void result(Map<String, String> fields, AquaCoErrorCode code) {
        fields.put(RESULT_CODE, code.name());
        fields.put(RESULT_MESSAGE, code.description());
    }

    private static String required(Element request, String name) {
        return SoapXml.childText(request, name)
                .orElseThrow(() -> new AquaCoFault(name + " is required"));
    }

    private static BigDecimal amount(String text) {
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            throw new AquaCoFault("PaidAmount is not a number");
        }
    }
}
