package com.paylink.wallet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;

class WalletDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");
    private static final UUID WALLET = UUID.randomUUID();

    @Test
    void ledgerEntryTakesItsSignFromTheType() {
        LedgerEntry credit = entry(LedgerEntryType.TOPUP, "10.00");
        LedgerEntry debit = entry(LedgerEntryType.HOLD, "10.00");

        assertThat(credit.amount()).isEqualTo(Money.egp("10.00"));
        assertThat(debit.amount()).isEqualTo(Money.egp("-10.00"));
    }

    @Test
    void ledgerEntryRejectsZeroNegativeInputAndWrongSign() {
        assertThatThrownBy(() -> entry(LedgerEntryType.TOPUP, "0.00")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> entry(LedgerEntryType.TOPUP, "-1.00")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new LedgerEntry(UUID.randomUUID(), WALLET, LedgerEntryType.HOLD,
                Money.egp("5.00"), null, null, null, "r", null, NOW)).isInstanceOf(DomainException.class);
    }

    @Test
    void balanceTotalIsAvailablePlusHeld() {
        Balance balance = new Balance(Money.egp("147.50"), Money.egp("352.50"));

        assertThat(balance.total()).isEqualTo(Money.egp("500.00"));
        assertThat(balance.canCover(Money.egp("147.50"))).isTrue();
        assertThat(balance.canCover(Money.egp("147.51"))).isFalse();
    }

    @Test
    void holdIsClosedExactlyOnce() {
        Hold hold = Hold.place(WALLET, "PL-1", Money.egp("10.00"), NOW);
        assertThat(hold.isActive()).isTrue();

        hold.release(NOW);

        assertThat(hold.getStatus()).isEqualTo(HoldStatus.RELEASED);
        assertThat(hold.getClosedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> hold.capture(NOW)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> hold.checkBelongsTo("PL-2")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Hold.place(WALLET, "PL-3", Money.ZERO, NOW)).isInstanceOf(DomainException.class);
    }

    @Test
    void customerStartsBasicAndIsUpgradedOnce() {
        UserAccount customer = UserAccount.registerCustomer(" Mona ", "01012345678", NOW);

        assertThat(customer.getName()).isEqualTo("Mona");
        assertThat(customer.getVerificationLevel()).isEqualTo(VerificationLevel.BASIC);
        customer.upgradeToVerified();
        assertThat(customer.isVerified()).isTrue();
        assertThatThrownBy(customer::upgradeToVerified).hasMessage("already verified");
    }

    @Test
    void onlyCustomersHaveALevel() {
        UserAccount agent = new UserAccount(UUID.randomUUID(), "A", "010", Role.AGENT, null, false, null, NOW);

        assertThatThrownBy(agent::upgradeToVerified).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new UserAccount(UUID.randomUUID(), "C", "011", Role.CUSTOMER, null, false, null,
                NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThat(Wallet.openFor(agent).ownerType()).isEqualTo(WalletOwnerType.AGENT);
    }

    @Test
    void timedBlockEndsByItself() {
        UserAccount customer = UserAccount.registerCustomer("Mona", "01012345678", NOW);

        customer.block(NOW.plus(Duration.ofMinutes(10)), NOW);

        assertThat(customer.isBlocked(NOW.plus(Duration.ofMinutes(9)))).isTrue();
        assertThat(customer.isBlocked(NOW.plus(Duration.ofMinutes(10)))).isFalse();
        assertThatThrownBy(() -> customer.unblock(NOW.plus(Duration.ofMinutes(11))))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> customer.block(NOW.minusSeconds(1), NOW)).isInstanceOf(DomainException.class);
    }

    @Test
    void refundRequestIsDecidedOnce() {
        RefundRequest request = RefundRequest.open(UUID.randomUUID(), WALLET, "PL-1", Money.egp("5.00"), null, NOW);

        request.reject(UUID.randomUUID(), "No", NOW);

        assertThat(request.getStatus()).isEqualTo(RefundRequestStatus.REJECTED);
        assertThat(request.getDecisionReason()).isEqualTo("No");
        assertThatThrownBy(() -> request.approve(UUID.randomUUID(), NOW)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> RefundRequest.open(UUID.randomUUID(), WALLET, "PL-2", Money.ZERO, null, NOW))
                .isInstanceOf(DomainException.class);
    }

    private static LedgerEntry entry(LedgerEntryType type, String amount) {
        return LedgerEntry.of(WALLET, type, Money.egp(amount), null, null, null, "test", null, NOW);
    }
}
