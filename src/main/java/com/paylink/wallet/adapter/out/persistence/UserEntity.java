package com.paylink.wallet.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Nationalized;

import com.paylink.wallet.domain.Role;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.domain.VerificationLevel;

/** Row of {@code wallet.users}. */
@Entity
@Table(schema = "wallet", name = "users")
class UserEntity {

    @Id
    private UUID id;

    @Nationalized
    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "phone_number", nullable = false, length = 20, unique = true)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_level", length = 20)
    private VerificationLevel verificationLevel;

    @Column(nullable = false)
    private boolean blocked;

    @Column(name = "blocked_until")
    private Instant blockedUntil;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected UserEntity() {
        // for JPA
    }

    static UserEntity from(UserAccount a) {
        UserEntity e = new UserEntity();
        e.id = a.getId();
        e.name = a.getName();
        e.phoneNumber = a.getPhoneNumber();
        e.role = a.getRole();
        e.verificationLevel = a.getVerificationLevel();
        e.blocked = a.isBlockedFlag();
        e.blockedUntil = a.getBlockedUntil();
        e.createdAt = a.getCreatedAt();
        return e;
    }

    UserAccount toDomain() {
        return new UserAccount(id, name, phoneNumber, role, verificationLevel, blocked, blockedUntil, createdAt);
    }
}
