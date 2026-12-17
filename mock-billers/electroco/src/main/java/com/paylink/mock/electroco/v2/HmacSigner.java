package com.paylink.mock.electroco.v2;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * ElectroCo API v2 request signing.
 *
 * <p>Every v2 request carries two headers:
 * <ul>
 *   <li>{@code X-ElectroCo-Timestamp}: Unix time in seconds</li>
 *   <li>{@code X-ElectroCo-Signature}: lowercase hex HMAC-SHA256, with the shared secret, of
 *       {@code METHOD + "\n" + PATH_AND_QUERY + "\n" + TIMESTAMP + "\n" + BODY}</li>
 * </ul>
 * Example string to sign for an inquiry: {@code "GET\n/api/v2/bills?meter_id=1234567890\n1765900800\n"}.
 */
public final class HmacSigner {

    public static final String TIMESTAMP_HEADER = "X-ElectroCo-Timestamp";
    public static final String SIGNATURE_HEADER = "X-ElectroCo-Signature";
    private static final String ALGORITHM = "HmacSHA256";

    private HmacSigner() {
    }

    public static String stringToSign(String method, String pathAndQuery, String timestamp, String body) {
        return method + "\n" + pathAndQuery + "\n" + timestamp + "\n" + (body == null ? "" : body);
    }

    public static String sign(String secret, String stringToSign) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(stringToSign.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }

    /** Compares in constant time, so the check does not leak how much of a signature was right. */
    public static boolean matches(String expected, String actual) {
        if (actual == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }
}
