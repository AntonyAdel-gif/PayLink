package com.paylink.wallet.application;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.NotFoundException;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.port.in.BlockAccountUseCase;
import com.paylink.wallet.port.in.GetAccountUseCase;
import com.paylink.wallet.port.in.RegisterCustomerUseCase;
import com.paylink.wallet.port.in.UpgradeVerificationUseCase;
import com.paylink.wallet.port.in.dto.AccountView;
import com.paylink.wallet.port.in.dto.RegisterCustomerCommand;
import com.paylink.wallet.port.in.dto.UserRole;
import com.paylink.wallet.port.out.UserAccountRepository;
import com.paylink.wallet.port.out.WalletRepository;

/** Accounts: register (FR-1), verify (FR-2), read, block and unblock (FR-19, FR-21). */
@Service
public class AccountService implements RegisterCustomerUseCase, UpgradeVerificationUseCase, GetAccountUseCase,
        BlockAccountUseCase {

    private final UserAccountRepository users;
    private final WalletRepository wallets;
    private final WalletAuditTrail audit;
    private final Clock clock;

    public AccountService(UserAccountRepository users, WalletRepository wallets, WalletAuditTrail audit,
            Clock clock) {
        this.users = users;
        this.wallets = wallets;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AccountView register(RegisterCustomerCommand command) {
        String phoneNumber = command.phoneNumber().strip();
        if (users.existsByPhoneNumber(phoneNumber)) {
            throw new DomainException("PHONE_ALREADY_EXISTS", "phone number already exists");
        }
        UserAccount customer = UserAccount.registerCustomer(command.name(), phoneNumber, clock.instant());
        Wallet wallet = Wallet.openFor(customer);
        users.save(customer);
        wallets.save(wallet);
        audit.record(customer.getId(), AuditAction.ACCOUNT_REGISTERED, WalletAuditTrail.ENTITY_USER,
                customer.getId(), null, "Customer registered with wallet " + wallet.id());
        return toView(customer, wallet.id());
    }

    @Override
    @Transactional
    public AccountView upgradeToVerified(UUID customerId, UUID actorId) {
        UserAccount customer = load(customerId);
        customer.upgradeToVerified();
        users.save(customer);
        audit.record(actorId, AuditAction.ACCOUNT_UPGRADED, WalletAuditTrail.ENTITY_USER, customerId, null,
                "Verification level upgraded from BASIC to VERIFIED");
        return toView(customer, walletIdOf(customer));
    }

    @Override
    @Transactional(readOnly = true)
    public AccountView getAccount(UUID userId) {
        UserAccount account = load(userId);
        return toView(account, walletIdOf(account));
    }

    @Override
    @Transactional
    public void block(UUID userId, Instant until, String reason, UUID actorId) {
        if (reason == null || reason.isBlank()) {
            throw new DomainException("BLOCK_REASON_REQUIRED", "A block needs a reason");
        }
        UserAccount account = load(userId);
        account.block(until, clock.instant());
        users.save(account);
        String period = until == null ? "until unblocked by support" : "until " + until;
        audit.record(actorId, AuditAction.ACCOUNT_BLOCKED, WalletAuditTrail.ENTITY_USER, userId, null,
                reason + " (blocked " + period + ")");
    }

    @Override
    @Transactional
    public void unblock(UUID userId, UUID actorId) {
        UserAccount account = load(userId);
        account.unblock(clock.instant());
        users.save(account);
        audit.record(actorId, AuditAction.ACCOUNT_UNBLOCKED, WalletAuditTrail.ENTITY_USER, userId, null,
                "Account unblocked");
    }

    private UserAccount load(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("User", userId));
    }

    private UUID walletIdOf(UserAccount account) {
        if (!account.hasWallet()) {
            return null;
        }
        return wallets.findByOwner(account.getId()).map(Wallet::id).orElse(null);
    }

    private AccountView toView(UserAccount account, UUID walletId) {
        Instant now = clock.instant();
        boolean blocked = account.isBlocked(now);
        return new AccountView(
                account.getId(),
                account.getName(),
                account.getPhoneNumber(),
                UserRole.valueOf(account.getRole().name()),
                account.isVerified(),
                blocked,
                blocked ? account.getBlockedUntil() : null,
                walletId);
    }
}
