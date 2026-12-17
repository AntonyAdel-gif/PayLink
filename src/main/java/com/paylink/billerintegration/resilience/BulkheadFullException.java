package com.paylink.billerintegration.resilience;

/**
 * The biller already has its maximum number of calls open, so this call was not made at all. Because the
 * request never left PayLink, a payment turned away here was certainly not received by the biller.
 */
public class BulkheadFullException extends RuntimeException {

    public BulkheadFullException(String billerCode, int maxConcurrentCalls) {
        super(billerCode + " already has " + maxConcurrentCalls + " calls open; call not made");
    }
}
