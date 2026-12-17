package com.paylink.billerintegration.aquaco;

/** AquaCo's answer could not be read. Treated as "no answer": the payment may or may not have been taken. */
class AquaCoAnswerException extends RuntimeException {

    AquaCoAnswerException(String message) {
        super(message);
    }
}
