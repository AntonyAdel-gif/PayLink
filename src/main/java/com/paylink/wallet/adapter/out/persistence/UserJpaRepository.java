package com.paylink.wallet.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data access to {@code wallet.users}. */
interface UserJpaRepository extends JpaRepository<UserEntity, UUID> {

    boolean existsByPhoneNumber(String phoneNumber);
}
