package com.paylink.wallet.port.in.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** FR-1: a new customer starts with a BASIC verification level and an empty wallet. */
public record RegisterCustomerCommand(
        @NotBlank String name,
        @NotBlank @Pattern(regexp = "^01[0-9]{9}$", message = "must be an Egyptian mobile number") String phoneNumber) {
}
