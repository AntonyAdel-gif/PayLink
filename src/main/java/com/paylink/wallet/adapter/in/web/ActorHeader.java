package com.paylink.wallet.adapter.in.web;

/**
 * Name of the request header that carries the id of the user making the request (written to the audit log).
 * There is no authentication yet; when it is added, the id will come from the authenticated user instead.
 */
final class ActorHeader {

    static final String NAME = "X-User-Id";

    private ActorHeader() {
    }
}
