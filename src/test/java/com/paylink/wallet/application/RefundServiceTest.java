package com.paylink.wallet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.wallet.domain.LedgerEntryType;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.port.in.dto.RefundRequestView;
import com.paylink.wallet.port.in.dto.RequestRefundCommand;

class RefundServiceTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-14T10:00:00Z"));
    private final UUID supportId = UUID.randomUUID();
    private InMemoryWalletStore store;
    private RefundService service;
    private UserAccount customer;
    private Wallet wallet;

    @BeforeEach
    void setUp() {
        store = new InMemoryWalletStore();
        service = new RefundService(store.refunds, store.wallets, store.ledger, store.auditTrail(), clock);
        customer = UserAccount.registerCustomer("Mona Ali", "01012345678", clock.instant());
        wallet = Wallet.openFor(customer);
        store.users.save(customer);
        store.wallets.save(wallet);
    }

    @Test
    void requestIsPendingAndMovesNoMoney() { // US-28 criterion 1
        RefundRequestView view = request("PL-1001");

        assertThat(view.status()).isEqualTo("PENDING");
        assertThat(view.decidedAt()).isNull();
        assertThat(store.ledger.entries).isEmpty();
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.REFUND_REQUESTED);
    }

    @Test
    void approvalWritesACompensatingEntry() { // US-28 criterion 2
        RefundRequestView view = request("PL-1001");

        RefundRequestView approved = service.approve(view.id(), supportId);

        assertThat(approved.status()).isEqualTo("APPROVED");
        assertThat(store.ledger.sumByWallet(wallet.id())).isEqualTo(Money.egp("352.50"));
        assertThat(store.ledger.entries.get(0).type()).isEqualTo(LedgerEntryType.REFUND);
        assertThat(store.audit.records).extracting(r -> r.action())
                .contains(AuditAction.REFUND_DECIDED, AuditAction.REFUND);
        assertThatThrownBy(() -> service.approve(view.id(), supportId)).isInstanceOf(DomainException.class);
    }

    @Test
    void rejectionNeedsAReasonAndMovesNoMoney() {
        RefundRequestView view = request("PL-1001");

        assertThatThrownBy(() -> service.reject(view.id(), supportId, "")).isInstanceOf(DomainException.class);
        RefundRequestView rejected = service.reject(view.id(), supportId, "Bill was correct");

        assertThat(rejected.status()).isEqualTo("REJECTED");
        assertThat(store.ledger.entries).isEmpty();
    }

    @Test
    void onePaymentHasAtMostOneRequestAndOnlyTheOwnersWallet() {
        request("PL-1001");

        assertThatThrownBy(() -> request("PL-1001")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.request(new RequestRefundCommand(UUID.randomUUID(), wallet.id(),
                "PL-2", Money.egp("1.00"), null))).isInstanceOf(DomainException.class);
    }

    private RefundRequestView request(String reference) {
        return service.request(new RequestRefundCommand(customer.getId(), wallet.id(), reference,
                Money.egp("352.50"), "Paid the wrong account"));
    }
}
