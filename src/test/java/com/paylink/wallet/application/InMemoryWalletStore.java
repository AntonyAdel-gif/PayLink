package com.paylink.wallet.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.paylink.audit.port.in.RecordAuditUseCase;
import com.paylink.audit.port.in.dto.RecordAuditCommand;
import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.Hold;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.LedgerEntryType;
import com.paylink.wallet.domain.RefundRequest;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.domain.WalletOwnerType;
import com.paylink.wallet.port.out.HoldRepository;
import com.paylink.wallet.port.out.LedgerRepository;
import com.paylink.wallet.port.out.RefundRequestRepository;
import com.paylink.wallet.port.out.UserAccountRepository;
import com.paylink.wallet.port.out.WalletRepository;

/** In-memory fakes of the Wallet module's outbound ports, so application tests need no database. */
final class InMemoryWalletStore {

    static final UUID SYSTEM_WALLET_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    final Users users = new Users();
    final Wallets wallets = new Wallets();
    final Ledger ledger = new Ledger();
    final Holds holds = new Holds();
    final Refunds refunds = new Refunds();
    final CapturingAudit audit = new CapturingAudit();

    InMemoryWalletStore() {
        wallets.save(new Wallet(SYSTEM_WALLET_ID, null, WalletOwnerType.SYSTEM, Money.EGP));
    }

    WalletAuditTrail auditTrail() {
        return new WalletAuditTrail(audit, users);
    }

    static final class Users implements UserAccountRepository {
        private final Map<UUID, UserAccount> rows = new HashMap<>();

        @Override
        public Optional<UserAccount> findById(UUID id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public boolean existsByPhoneNumber(String phoneNumber) {
            return rows.values().stream().anyMatch(u -> u.getPhoneNumber().equals(phoneNumber));
        }

        @Override
        public void save(UserAccount account) {
            rows.put(account.getId(), account);
        }
    }

    static final class Wallets implements WalletRepository {
        private final Map<UUID, Wallet> rows = new HashMap<>();
        int lockCount;

        @Override
        public Optional<Wallet> findById(UUID id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public Optional<Wallet> findByIdForUpdate(UUID id) {
            lockCount++;
            return findById(id);
        }

        @Override
        public Optional<Wallet> findByOwner(UUID ownerUserId) {
            return rows.values().stream().filter(w -> ownerUserId.equals(w.ownerUserId())).findFirst();
        }

        @Override
        public Wallet getSystemWallet() {
            return rows.get(SYSTEM_WALLET_ID);
        }

        @Override
        public void save(Wallet wallet) {
            rows.put(wallet.id(), wallet);
        }
    }

    static final class Ledger implements LedgerRepository {
        final List<LedgerEntry> entries = new ArrayList<>();

        @Override
        public void append(LedgerEntry entry) {
            entries.add(entry);
        }

        @Override
        public Money sumByWallet(UUID walletId) {
            return entries.stream().filter(e -> e.walletId().equals(walletId))
                    .map(LedgerEntry::amount).reduce(Money.ZERO, Money::add);
        }

        @Override
        public boolean existsByPaymentReferenceAndType(String paymentReference, LedgerEntryType type) {
            return entries.stream().anyMatch(e -> paymentReference.equals(e.paymentReference()) && e.type() == type);
        }

        @Override
        public List<LedgerEntry> findByWallet(UUID walletId, int page, int size) {
            return entries.stream().filter(e -> e.walletId().equals(walletId))
                    .sorted(Comparator.comparing(LedgerEntry::createdAt).reversed())
                    .skip((long) page * size).limit(size).toList();
        }

        List<LedgerEntry> of(UUID walletId) {
            return entries.stream().filter(e -> e.walletId().equals(walletId)).toList();
        }
    }

    static final class Holds implements HoldRepository {
        private final Map<UUID, Hold> rows = new HashMap<>();

        @Override
        public Optional<Hold> findById(UUID id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public Optional<Hold> findByIdForUpdate(UUID id) {
            return findById(id);
        }

        @Override
        public Optional<Hold> findByPaymentReference(String paymentReference) {
            return rows.values().stream().filter(h -> h.getPaymentReference().equals(paymentReference)).findFirst();
        }

        @Override
        public Money sumActiveByWallet(UUID walletId) {
            return rows.values().stream().filter(h -> h.getWalletId().equals(walletId) && h.isActive())
                    .map(Hold::getAmount).reduce(Money.ZERO, Money::add);
        }

        @Override
        public void save(Hold hold) {
            rows.put(hold.getId(), hold);
        }
    }

    static final class Refunds implements RefundRequestRepository {
        private final Map<UUID, RefundRequest> rows = new HashMap<>();

        @Override
        public Optional<RefundRequest> findById(UUID id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public boolean existsByPaymentReference(String paymentReference) {
            return rows.values().stream().anyMatch(r -> r.getPaymentReference().equals(paymentReference));
        }

        @Override
        public void save(RefundRequest request) {
            rows.put(request.getId(), request);
        }
    }

    static final class CapturingAudit implements RecordAuditUseCase {
        final List<RecordAuditCommand> records = new ArrayList<>();

        @Override
        public void record(RecordAuditCommand command) {
            records.add(command);
        }

        RecordAuditCommand last() {
            return records.get(records.size() - 1);
        }
    }
}
