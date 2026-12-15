package com.paylink.common.web;

import com.fasterxml.jackson.annotation.JsonIgnore;

import org.springframework.boot.jackson.JacksonMixin;

import com.paylink.common.domain.Money;

/**
 * JSON shape of {@link Money}: only {@code amount} and {@code currency}. Without this, Jackson would also write
 * the helper methods {@code isNegative()} and {@code isZero()} as fields. A mixin keeps the domain class free of
 * JSON annotations (ADR-0001).
 */
@JacksonMixin(Money.class)
abstract class MoneyJsonMixin {

    @JsonIgnore
    abstract boolean isNegative();

    @JsonIgnore
    abstract boolean isZero();
}
