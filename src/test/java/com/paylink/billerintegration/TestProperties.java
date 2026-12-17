package com.paylink.billerintegration;

import java.time.Duration;

/** Builds {@link BillerIntegrationProperties} pointing every biller at a stub, with a short timeout. */
public final class TestProperties {

    public static final Duration TIMEOUT = Duration.ofMillis(800);

    private TestProperties() {
    }

    public static BillerIntegrationProperties electroco(String baseUrl, String apiVersion) {
        return new BillerIntegrationProperties(TIMEOUT, 20,
                new BillerIntegrationProperties.ElectroCo(baseUrl, apiVersion, "test-secret", null, null),
                new BillerIntegrationProperties.AquaCo("http://unused", null, null),
                new BillerIntegrationProperties.TopUpNet("http://unused", "", "token", null, null));
    }

    public static BillerIntegrationProperties aquaco(String baseUrl) {
        return new BillerIntegrationProperties(TIMEOUT, 20,
                new BillerIntegrationProperties.ElectroCo("http://unused", "v1", "s", null, null),
                new BillerIntegrationProperties.AquaCo(baseUrl, null, null),
                new BillerIntegrationProperties.TopUpNet("http://unused", "", "token", null, null));
    }

    public static BillerIntegrationProperties topupnet(String baseUrl, String callbackUrl) {
        return new BillerIntegrationProperties(TIMEOUT, 20,
                new BillerIntegrationProperties.ElectroCo("http://unused", "v1", "s", null, null),
                new BillerIntegrationProperties.AquaCo("http://unused", null, null),
                new BillerIntegrationProperties.TopUpNet(baseUrl, callbackUrl, "test-token", null, null));
    }
}
