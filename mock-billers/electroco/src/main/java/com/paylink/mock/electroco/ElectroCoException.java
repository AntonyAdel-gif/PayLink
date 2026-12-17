package com.paylink.mock.electroco;

/** An ElectroCo error answer. Each API version's controller advice turns it into that version's format. */
public class ElectroCoException extends RuntimeException {

    private final transient ElectroCoError error;

    public ElectroCoException(ElectroCoError error, String message) {
        super(message);
        this.error = error;
    }

    public ElectroCoError getError() {
        return error;
    }
}
