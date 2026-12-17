package com.paylink.mock.aquaco;

/** A request AquaCo cannot process at all. Answered with a SOAP Fault (HTTP 500), not a business result. */
class AquaCoFault extends RuntimeException {

    private final transient AquaCoErrorCode errorCode;
    private final transient String faultCode;

    AquaCoFault(String message) {
        this("Client", AquaCoErrorCode.E200, message);
    }

    AquaCoFault(String faultCode, AquaCoErrorCode errorCode, String message) {
        super(message);
        this.faultCode = faultCode;
        this.errorCode = errorCode;
    }

    AquaCoErrorCode errorCode() {
        return errorCode;
    }

    String faultCode() {
        return faultCode;
    }
}
