package com.paylink.billerintegration.electroco;

/** ElectroCo answered with an error status (anything but 2xx and a 422 refusal). */
class ElectroCoCallException extends RuntimeException {

    private final int status;
    private final String code;

    ElectroCoCallException(int status, String code, String message) {
        super("ElectroCo " + status + " " + code + ": " + message);
        this.status = status;
        this.code = code;
    }

    int status() {
        return status;
    }

    String code() {
        return code;
    }
}
