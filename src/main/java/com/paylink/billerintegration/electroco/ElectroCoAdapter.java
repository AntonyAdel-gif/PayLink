package com.paylink.billerintegration.electroco;

import java.time.Clock;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import com.paylink.billerintegration.BillerIntegrationProperties;
import com.paylink.billerintegration.resilience.BillerConnection;
import com.paylink.billerintegration.resilience.BulkheadFullException;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryException;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * ElectroCo adapter (Adapter pattern): translates PayLink's biller port to ElectroCo's REST/JSON API.
 * The API version (v1 or v2) is chosen from {@code paylink.billers.electroco.api-version}.
 *
 * <p>How answers are translated, so a payment is only refunded when ElectroCo certainly did not take it:
 * <ul>
 *   <li>paid → PAID; refused (422) or rejected input (4xx) → REFUSED with ElectroCo's code;</li>
 *   <li>503 (ElectroCo down) or a full bulkhead → REFUSED, because the payment was not taken;</li>
 *   <li>timeout, lost connection, other 5xx or an unreadable answer → TIMEOUT (the payment becomes Unknown).</li>
 * </ul>
 */
@Component
public class ElectroCoAdapter implements BillerGateway {

    public static final String CODE = "ELECTROCO";
    private static final Logger LOG = LoggerFactory.getLogger(ElectroCoAdapter.class);
    private static final String ACCOUNT_FIELD = "meterNumber";
    private static final int NOT_FOUND = 404;
    private static final int UNAVAILABLE = 503;

    private final BillerConnection connection;
    private final ElectroCoApi api;

    public ElectroCoAdapter(BillerIntegrationProperties properties, Clock clock) {
        BillerIntegrationProperties.ElectroCo settings = properties.electroco();
        this.connection = new BillerConnection(properties.connection(CODE, settings.baseUrl(), settings.timeout(),
                settings.maxConcurrentCalls()));
        this.api = chooseApi(settings, clock);
    }

    private static ElectroCoApi chooseApi(BillerIntegrationProperties.ElectroCo settings, Clock clock) {
        JsonMapper json = JsonMapper.builder().build();
        String version = settings.apiVersion() == null ? "v1" : settings.apiVersion().trim().toLowerCase(Locale.ROOT);
        return switch (version) {
            case "v1" -> new ElectroCoV1Api(json);
            case "v2" -> new ElectroCoV2Api(json, new ElectroCoSigner(settings.v2Secret()), clock);
            default -> throw new IllegalStateException(
                    "paylink.billers.electroco.api-version must be v1 or v2, not " + settings.apiVersion());
        };
    }

    @Override
    public String billerCode() {
        return CODE;
    }

    @Override
    public BillInfo inquire(BillInquiryRequest request) {
        String meter = accountOf(request.fields());
        try {
            ElectroCoApi.Bill bill = api.inquire(connection, meter);
            return new BillInfo(bill.meterNumber(), bill.customerName(), bill.amountDue(), bill.billNumber());
        } catch (ElectroCoCallException ex) {
            if (ex.status() == NOT_FOUND) {
                throw BillInquiryException.notFound(CODE, meter);
            }
            if (ex.status() >= 400 && ex.status() < 500 && ex.status() != 401) {
                throw new BillInquiryException("BILL_INQUIRY_REJECTED", "ElectroCo: " + ex.getMessage());
            }
            LOG.warn("ElectroCo inquiry for {} failed: {}", meter, ex.getMessage());
            throw BillInquiryException.billerUnavailable(CODE);
        } catch (RestClientException | BulkheadFullException | JacksonException | IllegalArgumentException ex) {
            LOG.warn("ElectroCo inquiry for {} got no usable answer: {}", meter, ex.getMessage());
            throw BillInquiryException.billerUnavailable(CODE);
        }
    }

    @Override
    public BillerResult pay(BillerPaymentRequest request) {
        try {
            return toResult(api.pay(connection, request.paymentReference(), request.accountRef(), request.amount()));
        } catch (ElectroCoCallException ex) {
            return refusedOrUnknown(request.paymentReference(), ex);
        } catch (BulkheadFullException ex) {
            LOG.warn("Payment {} not sent: {}", request.paymentReference(), ex.getMessage());
            return BillerResult.refused("BILLER_BUSY", "ElectroCo is busy, the payment was not sent");
        } catch (RestClientException | JacksonException | IllegalArgumentException ex) {
            LOG.warn("Payment {} to ElectroCo got no usable answer: {}", request.paymentReference(), ex.getMessage());
            return BillerResult.timeout();
        }
    }

    @Override
    public BillerResult queryStatus(String paymentReference) {
        try {
            return toResult(api.status(connection, paymentReference));
        } catch (ElectroCoCallException ex) {
            if (ex.status() == NOT_FOUND) {
                return BillerResult.refused("NOT_RECEIVED", "ElectroCo never received the payment");
            }
            LOG.warn("Re-query of {} at ElectroCo failed: {}", paymentReference, ex.getMessage());
            return BillerResult.timeout();
        } catch (RestClientException | BulkheadFullException | JacksonException | IllegalArgumentException ex) {
            LOG.warn("Re-query of {} at ElectroCo got no usable answer: {}", paymentReference, ex.getMessage());
            return BillerResult.timeout();
        }
    }

    private static BillerResult toResult(ElectroCoApi.Answer answer) {
        if (answer.paid()) {
            return BillerResult.paid(answer.receiptNumber());
        }
        String message = answer.message() != null ? "ElectroCo refused the payment: " + answer.message()
                : "ElectroCo refused the payment";
        return BillerResult.refused(answer.errorCode(), message);
    }

    /** 4xx: ElectroCo rejected the request, nothing was paid. 503: down, nothing was paid. Else: unknown. */
    private static BillerResult refusedOrUnknown(String reference, ElectroCoCallException ex) {
        if (ex.status() == UNAVAILABLE) {
            return BillerResult.refused("BILLER_UNAVAILABLE", "ElectroCo is unavailable, the payment was not taken");
        }
        if (ex.status() >= 400 && ex.status() < 500) {
            return BillerResult.refused(ex.code(), "ElectroCo rejected the payment: " + ex.getMessage());
        }
        LOG.warn("Payment {} to ElectroCo: unexpected answer {}", reference, ex.getMessage());
        return BillerResult.timeout();
    }

    private static String accountOf(Map<String, String> fields) {
        String meter = fields.get(ACCOUNT_FIELD);
        if (meter == null || meter.isBlank()) {
            meter = fields.values().stream().filter(v -> v != null && !v.isBlank()).findFirst()
                    .orElseThrow(() -> new BillInquiryException("MISSING_FIELD", "The meter number is required"));
        }
        return meter.strip();
    }
}
