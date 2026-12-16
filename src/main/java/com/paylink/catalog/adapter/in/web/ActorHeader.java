package com.paylink.catalog.adapter.in.web;

/**
 * Name of the request header that carries the id of the user making the request (written to the audit log).
 * Same header as the other modules; there is no authentication yet.
 */
final class ActorHeader {

    static final String NAME = "X-User-Id";

    private ActorHeader() {
    }
}
