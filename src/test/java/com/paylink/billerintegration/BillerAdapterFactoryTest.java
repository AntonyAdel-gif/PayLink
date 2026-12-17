package com.paylink.billerintegration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.DomainException;
import com.paylink.payment.port.out.biller.BillInfo;
import com.paylink.payment.port.out.biller.BillInquiryRequest;
import com.paylink.payment.port.out.biller.BillerGateway;
import com.paylink.payment.port.out.biller.BillerPaymentRequest;
import com.paylink.payment.port.out.biller.BillerResult;

class BillerAdapterFactoryTest {

    private static BillerGateway gateway(String code) {
        return new BillerGateway() {
            @Override
            public String billerCode() {
                return code;
            }

            @Override
            public BillInfo inquire(BillInquiryRequest request) {
                return null;
            }

            @Override
            public BillerResult pay(BillerPaymentRequest request) {
                return BillerResult.timeout();
            }

            @Override
            public BillerResult queryStatus(String paymentReference) {
                return BillerResult.timeout();
            }
        };
    }

    @Test
    void findsTheAdapterForACodeIgnoringCase() {
        BillerGateway electroco = gateway("ELECTROCO");
        BillerAdapterFactory factory = new BillerAdapterFactory(List.of(electroco, gateway("AQUACO")));

        assertThat(factory.forBiller("ELECTROCO")).isSameAs(electroco);
        assertThat(factory.forBiller(" electroco ")).isSameAs(electroco);
    }

    @Test
    void unknownBillerIsNotSupported() {
        BillerAdapterFactory factory = new BillerAdapterFactory(List.of(gateway("ELECTROCO")));

        assertThatThrownBy(() -> factory.forBiller("NETCO"))
                .isInstanceOfSatisfying(DomainException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("BILLER_NOT_SUPPORTED"));
    }

    @Test
    void twoAdaptersForOneBillerFailAtStartup() {
        assertThatThrownBy(() -> new BillerAdapterFactory(List.of(gateway("AQUACO"), gateway("aquaco"))))
                .isInstanceOf(IllegalStateException.class);
    }
}
