package com.paylink.billerintegration;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import com.paylink.billerintegration.resilience.ConnectionSettings;

/**
 * Where the billers are and how long PayLink waits for them, from {@code paylink.billers} in application.yml.
 * Every biller may override the shared {@code live-timeout} and {@code max-concurrent-calls}.
 *
 * @param liveTimeout        how long a live call may take before the payment becomes Unknown (brief 2.6: 10 s)
 * @param maxConcurrentCalls calls one biller may have open at once (bulkhead); more are turned away at once
 */
@ConfigurationProperties(prefix = "paylink.billers")
public record BillerIntegrationProperties(
        @DefaultValue("10s") Duration liveTimeout,
        @DefaultValue("20") int maxConcurrentCalls,
        @DefaultValue ElectroCo electroco,
        @DefaultValue AquaCo aquaco,
        @DefaultValue TopUpNet topupnet) {

    /** Connection settings for a biller, falling back to the shared timeout and bulkhead size. */
    public ConnectionSettings connection(String billerCode, String baseUrl, Duration timeout, Integer maxCalls) {
        return new ConnectionSettings(billerCode, baseUrl, timeout != null ? timeout : liveTimeout,
                maxCalls != null ? maxCalls : maxConcurrentCalls);
    }

    /**
     * ElectroCo. Moving to the v2 API (Phase 2 change request) is only {@code api-version: v2} plus the secret.
     *
     * @param apiVersion v1 (pounds, unsigned) or v2 (piasters, signed)
     * @param v2Secret   shared secret for v2 request signing
     */
    public record ElectroCo(
            @DefaultValue("http://localhost:8081") String baseUrl,
            @DefaultValue("v1") String apiVersion,
            @DefaultValue("electroco-dev-secret") String v2Secret,
            Duration timeout,
            Integer maxConcurrentCalls) {
    }

    /** AquaCo (SOAP-style XML). {@code base-url} is the host; the adapter adds /soap/billing. */
    public record AquaCo(
            @DefaultValue("http://localhost:8082") String baseUrl,
            Duration timeout,
            Integer maxConcurrentCalls) {
    }

    /**
     * TopUpNet (asynchronous).
     *
     * @param callbackUrl   PayLink's callback URL sent with every top-up; empty = TopUpNet's configured default
     * @param callbackToken shared token TopUpNet sends in X-TopUpNet-Token; callbacks without it are refused
     */
    public record TopUpNet(
            @DefaultValue("http://localhost:8083") String baseUrl,
            @DefaultValue("") String callbackUrl,
            @DefaultValue("topupnet-dev-token") String callbackToken,
            Duration timeout,
            Integer maxConcurrentCalls) {
    }
}
