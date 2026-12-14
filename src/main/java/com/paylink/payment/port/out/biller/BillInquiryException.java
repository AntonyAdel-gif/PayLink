package com.paylink.payment.port.out.biller;

import com.paylink.common.domain.DomainException;

/** An inquiry could not return a bill. No payment is created. */
public class BillInquiryException extends DomainException {

    public BillInquiryException(String code, String message) {
        super(code, message);
    }

    public static BillInquiryException notFound(String billerCode, String accountRef) {
        return new BillInquiryException("BILL_NOT_FOUND", "No bill found at " + billerCode + " for " + accountRef);
    }

    public static BillInquiryException billerUnavailable(String billerCode) {
        return new BillInquiryException("BILLER_UNAVAILABLE", billerCode + " is not answering, try again later");
    }
}
