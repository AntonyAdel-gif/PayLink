package com.paylink.billerintegration;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.paylink.common.domain.DomainException;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerGatewayProvider;

/**
 * Finds the adapter for a biller code (Factory pattern). Every {@link BillerGateway} bean registers itself
 * by its code, so adding a biller (hard case 8) is a new adapter class plus configuration: nothing here or in
 * Payment Processing changes.
 */
@Component
public class BillerAdapterFactory implements BillerGatewayProvider {

    private final Map<String, BillerGateway> byCode = new HashMap<>();

    /** Spring: every BillerGateway bean in the context (none is fine: then every biller is not supported). */
    @Autowired
    public BillerAdapterFactory(ObjectProvider<BillerGateway> gateways) {
        this(gateways.orderedStream().toList());
    }

    BillerAdapterFactory(List<BillerGateway> gateways) {
        for (BillerGateway gateway : gateways) {
            BillerGateway previous = byCode.put(normalise(gateway.billerCode()), gateway);
            if (previous != null) {
                throw new IllegalStateException("Two adapters for biller " + gateway.billerCode());
            }
        }
    }

    @Override
    public BillerGateway forBiller(String billerCode) {
        BillerGateway gateway = billerCode == null ? null : byCode.get(normalise(billerCode));
        if (gateway == null) {
            throw new DomainException("BILLER_NOT_SUPPORTED", "No adapter is available for biller " + billerCode);
        }
        return gateway;
    }

    private static String normalise(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
