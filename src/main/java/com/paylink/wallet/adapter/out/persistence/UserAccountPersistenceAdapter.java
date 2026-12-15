package com.paylink.wallet.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.port.out.UserAccountRepository;

/** Implements {@link UserAccountRepository} with Spring Data JPA on the {@code wallet} schema only (ADR-0003). */
@Component
class UserAccountPersistenceAdapter implements UserAccountRepository {

    private final UserJpaRepository jpa;

    UserAccountPersistenceAdapter(UserJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<UserAccount> findById(UUID id) {
        return jpa.findById(id).map(UserEntity::toDomain);
    }

    @Override
    public boolean existsByPhoneNumber(String phoneNumber) {
        return jpa.existsByPhoneNumber(phoneNumber);
    }

    @Override
    public void save(UserAccount account) {
        jpa.save(UserEntity.from(account));
    }
}
