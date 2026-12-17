package com.paylink.mock.electroco;

/** ElectroCo's errors, with the HTTP status and the error code of each API version. */
public enum ElectroCoError {
    METER_NOT_FOUND(404, "METER_NOT_FOUND", "UNKNOWN_METER"),
    INVALID_AMOUNT(400, "INVALID_AMOUNT", "INVALID_AMOUNT"),
    INVALID_REQUEST(400, "INVALID_REQUEST", "MALFORMED_REQUEST"),
    PAYMENT_NOT_FOUND(404, "PAYMENT_NOT_FOUND", "PAYMENT_NOT_FOUND"),
    SERVICE_UNAVAILABLE(503, "SERVICE_UNAVAILABLE", "SERVICE_UNAVAILABLE");

    private final int httpStatus;
    private final String v1Code;
    private final String v2Code;

    ElectroCoError(int httpStatus, String v1Code, String v2Code) {
        this.httpStatus = httpStatus;
        this.v1Code = v1Code;
        this.v2Code = v2Code;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String v1Code() {
        return v1Code;
    }

    public String v2Code() {
        return v2Code;
    }
}
