package com.paylink.billerintegration.electroco;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Signs ElectroCo v2 requests: lowercase hex HMAC-SHA256, with the shared secret, of
 * {@code METHOD + "\n" + PATH_AND_QUERY + "\n" + TIMESTAMP + "\n" + BODY}. The timestamp is Unix seconds.
 */
final class ElectroCoSigner {

    static final String TIMESTAMP_HEADER = "X-ElectroCo-Timestamp";
    static final String SIGNATURE_HEADER = "X-ElectroCo-Signature";
    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    ElectroCoSigner(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("paylink.billers.electroco.v2-secret is required for API v2");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    String sign(String method, String pathAndQuery, String timestamp, String body) {
        String toSign = method + "\n" + pathAndQuery + "\n" + timestamp + "\n" + (body == null ? "" : body);
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(toSign.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}
