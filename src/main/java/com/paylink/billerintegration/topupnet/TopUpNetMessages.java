package com.paylink.billerintegration.topupnet;

import java.util.Map;

/** PayLink's words for TopUpNet's failure codes. Unknown codes get a general message. */
final class TopUpNetMessages {

    private static final Map<String, String> MESSAGES = Map.of(
            "INVALID_MSISDN", "TopUpNet refused the top-up: the phone number is not valid",
            "INVALID_AMOUNT", "TopUpNet refused the top-up: the amount is not valid",
            "NUMBER_NOT_ELIGIBLE", "TopUpNet could not top up this number",
            "OPERATOR_BARRED", "TopUpNet could not top up this number: the line is barred");

    private TopUpNetMessages() {
    }

    static String failure(String code) {
        if (code == null) {
            return "TopUpNet could not complete the top-up";
        }
        return MESSAGES.getOrDefault(code, "TopUpNet could not complete the top-up");
    }
}
