package com.paylink.billerintegration.aquaco;

import java.util.Map;

/**
 * AquaCo's own result codes and what they mean in PayLink's words. The biller's code is kept on the payment
 * (as the refusal's error code) so support can look it up; the message is what PayLink shows.
 */
final class AquaCoErrorCodes {

    static final String OK = "A000";
    static final String ACCOUNT_NOT_FOUND = "E101";
    static final String TRANSACTION_NOT_FOUND = "E104";
    static final String SYSTEM_UNAVAILABLE = "E900";

    private static final Map<String, String> MESSAGES = Map.of(
            ACCOUNT_NOT_FOUND, "AquaCo has no account with this number",
            "E102", "AquaCo refused the payment: the amount is above the outstanding bill",
            "E103", "AquaCo refused the payment: the amount is not valid",
            TRANSACTION_NOT_FOUND, "AquaCo never received the payment",
            "E200", "AquaCo could not read the request",
            SYSTEM_UNAVAILABLE, "AquaCo is unavailable",
            "E999", "AquaCo refused the payment");

    private AquaCoErrorCodes() {
    }

    /** PayLink's message for an AquaCo code; unknown codes keep AquaCo's own text. */
    static String message(String code, String aquaCoMessage) {
        String known = MESSAGES.get(code);
        if (known != null) {
            return known;
        }
        return aquaCoMessage == null || aquaCoMessage.isBlank() ? "AquaCo refused the payment"
                : "AquaCo refused the payment: " + aquaCoMessage;
    }
}
