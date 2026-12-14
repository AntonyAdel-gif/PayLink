package com.paylink.wallet.port.out;

import java.util.Optional;
import java.util.UUID;

import com.paylink.wallet.domain.UserAccount;

/** Users of the wallet schema ({@code wallet.users}). */
public interface UserAccountRepository {

    Optional<UserAccount> findById(UUID id);

    boolean existsByPhoneNumber(String phoneNumber);

    /** Inserts a new user or updates an existing one. */
    void save(UserAccount account);
}
