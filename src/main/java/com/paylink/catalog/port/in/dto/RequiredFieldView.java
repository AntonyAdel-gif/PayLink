package com.paylink.catalog.port.in.dto;

/** An input the customer must give for a service, e.g. name "meterNumber", label "Meter number". */
public record RequiredFieldView(String name, String label, String dataType, boolean required) {
}
