package com.paylink.wallet.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.paylink.common.domain.DomainException;

/**
 * A PayLink user: customer, agent, admin or support employee (FR-1, FR-2, FR-19, FR-21).
 *
 * <p>Only customers have a verification level. Any user can be blocked: {@code blockedUntil} null with
 * {@code blocked} true means "until support unblocks"; a velocity block (FR-19) ends by itself at
 * {@code blockedUntil}.
 */
public class UserAccount {

    private final UUID id;
    private final String name;
    private final String phoneNumber;
    private final Role role;
    private VerificationLevel verificationLevel;
    private boolean blocked;
    private Instant blockedUntil;
    private final Instant createdAt;

    public UserAccount(UUID id, String name, String phoneNumber, Role role, VerificationLevel verificationLevel,
            boolean blocked, Instant blockedUntil, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = requireText(name, "name");
        this.phoneNumber = requireText(phoneNumber, "phone number");
        this.role = Objects.requireNonNull(role, "role");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        if ((role == Role.CUSTOMER) != (verificationLevel != null)) {
            throw new IllegalArgumentException("Only a customer has a verification level, and every customer has one");
        }
        this.verificationLevel = verificationLevel;
        this.blocked = blocked;
        this.blockedUntil = blocked ? blockedUntil : null;
    }

    /** FR-1: a new customer starts BASIC and not blocked. */
    public static UserAccount registerCustomer(String name, String phoneNumber, Instant now) {
        return new UserAccount(UUID.randomUUID(), name.strip(), phoneNumber.strip(), Role.CUSTOMER,
                VerificationLevel.BASIC, false, null, now);
    }

    /** FR-2. Only a BASIC customer can be upgraded (US-2: "already verified" otherwise). */
    public void upgradeToVerified() {
        if (role != Role.CUSTOMER) {
            throw new DomainException("NOT_A_CUSTOMER", "Only a customer can be verified");
        }
        if (verificationLevel == VerificationLevel.VERIFIED) {
            throw new DomainException("ALREADY_VERIFIED", "already verified");
        }
        verificationLevel = VerificationLevel.VERIFIED;
    }

    /**
     * FR-19, FR-21: block the account. {@code until} null means until support unblocks it; otherwise it must be
     * in the future. Blocking an already blocked account replaces the end time.
     */
    public void block(Instant until, Instant now) {
        if (until != null && !until.isAfter(now)) {
            throw new DomainException("BLOCK_END_IN_PAST", "The block must end in the future");
        }
        blocked = true;
        blockedUntil = until;
    }

    /** FR-21: support unblocks the account. */
    public void unblock(Instant now) {
        if (!isBlocked(now)) {
            throw new DomainException("NOT_BLOCKED", "account is not blocked");
        }
        blocked = false;
        blockedUntil = null;
    }

    /** True while a block is in force: indefinite, or not yet past its end time. */
    public boolean isBlocked(Instant now) {
        return blocked && (blockedUntil == null || now.isBefore(blockedUntil));
    }

    public boolean isVerified() {
        return verificationLevel == VerificationLevel.VERIFIED;
    }

    public boolean hasWallet() {
        return role == Role.CUSTOMER || role == Role.AGENT;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public Role getRole() {
        return role;
    }

    public VerificationLevel getVerificationLevel() {
        return verificationLevel;
    }

    /** The stored block flag; use {@link #isBlocked(Instant)} to know whether the block is still in force. */
    public boolean isBlockedFlag() {
        return blocked;
    }

    public Instant getBlockedUntil() {
        return blockedUntil;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("A user needs a " + field);
        }
        return value;
    }
}
