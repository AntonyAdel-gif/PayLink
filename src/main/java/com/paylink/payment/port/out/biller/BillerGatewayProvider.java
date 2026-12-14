package com.paylink.payment.port.out.biller;

/**
 * Finds the adapter for a biller code (Factory pattern). Implemented by BillerAdapterFactory in
 * com.paylink.billerintegration, so adding a biller changes only that module and configuration.
 */
public interface BillerGatewayProvider {

    /** @throws com.paylink.common.domain.DomainException with code BILLER_NOT_SUPPORTED if no adapter exists */
    BillerGateway forBiller(String billerCode);
}
