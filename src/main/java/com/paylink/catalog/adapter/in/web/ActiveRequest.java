package com.paylink.catalog.adapter.in.web;

import jakarta.validation.constraints.NotNull;

/** Body of PUT .../active: {"active": false} disables, {"active": true} enables. */
public record ActiveRequest(@NotNull Boolean active) {
}
