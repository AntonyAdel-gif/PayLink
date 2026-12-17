package com.paylink.mock.topupnet;

/** A TopUpNet error answer: HTTP status plus TopUpNet's own error code. */
public class TopUpNetException extends RuntimeException {

    private final int httpStatus;
    private final String code;

    public TopUpNetException(int httpStatus, String code, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.code = code;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String code() {
        return code;
    }
}
