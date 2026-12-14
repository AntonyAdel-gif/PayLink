/**
 * Biller Integration module: one adapter per biller, each implementing
 * com.paylink.payment.port.out.biller.BillerGateway. It owns no tables. No other module may depend on this
 * package (ADR-0001, rule 4).
 */
package com.paylink.billerintegration;
