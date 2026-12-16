package com.paylink.catalog.adapter.in.web;

import jakarta.validation.constraints.NotBlank;

/** Body of PUT /api/v1/admin/billers/{billerId}. The code cannot change. */
public record UpdateBillerRequest(@NotBlank String name, @NotBlank String protocol) {
}
