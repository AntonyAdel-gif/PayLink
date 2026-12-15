package com.paylink.wallet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.wallet.domain.Role;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.port.in.dto.AccountView;
import com.paylink.wallet.port.in.dto.RegisterCustomerCommand;
import com.paylink.wallet.port.in.dto.UserRole;

class AccountServiceTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-14T10:00:00Z"));
    private InMemoryWalletStore store;
    private AccountService service;
    private UserAccount admin;
    private UserAccount support;

    @BeforeEach
    void setUp() {
        store = new InMemoryWalletStore();
        service = new AccountService(store.users, store.wallets, store.auditTrail(), clock);
        admin = staff(Role.ADMIN, "01000000001");
        support = staff(Role.SUPPORT, "01000000002");
    }

    @Test
    void registerCreatesABasicCustomerWithAnEmptyWallet() { // US-1 criterion 1
        AccountView view = register("01012345678");

        assertThat(view.role()).isEqualTo(UserRole.CUSTOMER);
        assertThat(view.verified()).isFalse();
        assertThat(view.blocked()).isFalse();
        assertThat(view.walletId()).isNotNull();
        assertThat(store.ledger.sumByWallet(view.walletId())).isEqualTo(Money.ZERO);
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.ACCOUNT_REGISTERED);
    }

    @Test
    void phoneNumberCanBeRegisteredOnlyOnce() { // US-1 criterion 2
        register("01012345678");

        assertThatThrownBy(() -> register("01012345678"))
                .isInstanceOf(DomainException.class).hasMessage("phone number already exists");
    }

    @Test
    void adminUpgradesACustomerOnce() { // US-2
        AccountView customer = register("01012345678");

        AccountView upgraded = service.upgradeToVerified(customer.userId(), admin.getId());

        assertThat(upgraded.verified()).isTrue();
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.ACCOUNT_UPGRADED);
        assertThat(store.audit.last().actorRole()).isEqualTo("ADMIN");
        assertThatThrownBy(() -> service.upgradeToVerified(customer.userId(), admin.getId()))
                .isInstanceOf(DomainException.class).hasMessage("already verified");
    }

    @Test
    void supportBlocksAndUnblocksWithAuditRecords() { // US-23
        AccountView customer = register("01012345678");

        service.block(customer.userId(), null, "Suspicious activity", support.getId());
        assertThat(service.getAccount(customer.userId()).blocked()).isTrue();
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.ACCOUNT_BLOCKED);

        service.unblock(customer.userId(), support.getId());
        assertThat(service.getAccount(customer.userId()).blocked()).isFalse();
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.ACCOUNT_UNBLOCKED);
        assertThat(store.audit.last().actorRole()).isEqualTo("SUPPORT");
    }

    @Test
    void velocityBlockEndsByItselfAfterTenMinutes() { // US-21
        AccountView customer = register("01012345678");

        service.block(customer.userId(), clock.instant().plus(Duration.ofMinutes(10)), "Velocity limit", null);
        AccountView blocked = service.getAccount(customer.userId());
        assertThat(blocked.blocked()).isTrue();
        assertThat(blocked.blockedUntil()).isEqualTo(Instant.parse("2026-12-14T10:10:00Z"));
        assertThat(store.audit.last().actorRole()).isEqualTo("SYSTEM");

        clock.advance(Duration.ofMinutes(10));
        assertThat(service.getAccount(customer.userId()).blocked()).isFalse();
    }

    @Test
    void blockNeedsAReasonAndAnExistingUser() {
        AccountView customer = register("01012345678");

        assertThatThrownBy(() -> service.block(customer.userId(), null, " ", support.getId()))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.getAccount(UUID.randomUUID())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void staffHaveNoWallet() {
        assertThat(service.getAccount(admin.getId()).walletId()).isNull();
    }

    private AccountView register(String phone) {
        return service.register(new RegisterCustomerCommand("Mona Ali", phone));
    }

    private UserAccount staff(Role role, String phone) {
        UserAccount user = new UserAccount(UUID.randomUUID(), role.name(), phone, role, null, false, null,
                clock.instant());
        store.users.save(user);
        return user;
    }
}
