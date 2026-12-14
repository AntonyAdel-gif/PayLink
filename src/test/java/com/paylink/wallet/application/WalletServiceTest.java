package com.paylink.wallet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.paylink.audit.port.in.dto.AuditAction;
import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.common.domain.NotFoundException;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.LedgerEntryType;
import com.paylink.wallet.domain.Role;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.port.in.dto.BalanceView;
import com.paylink.wallet.port.in.dto.CaptureHoldCommand;
import com.paylink.wallet.port.in.dto.HoldFundsCommand;
import com.paylink.wallet.port.in.dto.HoldResult;
import com.paylink.wallet.port.in.dto.LedgerEntryView;
import com.paylink.wallet.port.in.dto.PayCommissionCommand;
import com.paylink.wallet.port.in.dto.ReleaseHoldCommand;
import com.paylink.wallet.port.in.dto.TopUpCommand;
import com.paylink.wallet.port.in.dto.TopUpSource;

class WalletServiceTest {

    private static final String GOOD_CARD = "4111111111111111";
    private static final String DECLINED_CARD = "4000000000000002";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-14T10:00:00Z"));
    private InMemoryWalletStore store;
    private WalletService service;
    private UserAccount customer;
    private Wallet customerWallet;
    private UserAccount agent;
    private Wallet agentWallet;

    @BeforeEach
    void setUp() {
        store = new InMemoryWalletStore();
        service = new WalletService(store.wallets, store.ledger, store.holds, store.users,
                (card, amount) -> !card.endsWith("0002"), store.auditTrail(), clock);
        customer = UserAccount.registerCustomer("Mona Ali", "01012345678", clock.instant());
        customerWallet = Wallet.openFor(customer);
        agent = new UserAccount(UUID.randomUUID(), "Agent", "01099999999", Role.AGENT, null, false, null,
                clock.instant());
        agentWallet = Wallet.openFor(agent);
        store.users.save(customer);
        store.users.save(agent);
        store.wallets.save(customerWallet);
        store.wallets.save(agentWallet);
    }

    // ---------- FR-4 top-up ----------

    @Test
    void cardTopUpAddsLedgerEntryAndAuditRecord() {
        topUpByCard(customerWallet, "100.00");

        BalanceView balance = topUpByCard(customerWallet, "200.00");

        assertThat(balance.available()).isEqualTo(Money.egp("300.00"));
        assertThat(store.ledger.of(customerWallet.id())).extracting(LedgerEntry::amount)
                .containsExactly(Money.egp("100.00"), Money.egp("200.00"));
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.WALLET_TOPUP);
        assertThat(store.audit.last().actorRole()).isEqualTo("CUSTOMER");
        assertThat(store.audit.last().amount()).isEqualTo(Money.egp("200.00"));
    }

    @Test
    void declinedCardWritesNothing() {
        topUpByCard(customerWallet, "100.00");
        int auditBefore = store.audit.records.size();

        assertThatThrownBy(() -> service.topUp(new TopUpCommand(customerWallet.id(), Money.egp("50.00"),
                TopUpSource.CARD, customer.getId(), DECLINED_CARD)))
                .isInstanceOf(DomainException.class).hasMessage("card declined");

        assertThat(store.ledger.of(customerWallet.id())).hasSize(1);
        assertThat(service.getBalance(customerWallet.id()).available()).isEqualTo(Money.egp("100.00"));
        assertThat(store.audit.records).hasSize(auditBefore);
    }

    @Test
    void agentCashTopUpRecordsTheAgentAsSource() {
        service.topUp(new TopUpCommand(customerWallet.id(), Money.egp("500.00"), TopUpSource.AGENT_CASH,
                agent.getId(), null));

        LedgerEntry entry = store.ledger.of(customerWallet.id()).get(0);
        assertThat(entry.amount()).isEqualTo(Money.egp("500.00"));
        assertThat(entry.source()).isEqualTo("AGENT_CASH");
        assertThat(entry.createdBy()).isEqualTo(agent.getId());
        assertThat(store.audit.last().actorRole()).isEqualTo("AGENT");
    }

    @Test
    void onlyAnAgentCanSubmitCash() {
        assertThatThrownBy(() -> service.topUp(new TopUpCommand(customerWallet.id(), Money.egp("10.00"),
                TopUpSource.AGENT_CASH, customer.getId(), null)))
                .isInstanceOf(DomainException.class).hasMessageContaining("agent");
    }

    @Test
    void topUpMustBePositiveAndWalletMustExist() {
        assertThatThrownBy(() -> service.topUp(new TopUpCommand(customerWallet.id(), Money.ZERO,
                TopUpSource.CARD, customer.getId(), GOOD_CARD))).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.topUp(new TopUpCommand(UUID.randomUUID(), Money.egp("1.00"),
                TopUpSource.CARD, customer.getId(), GOOD_CARD))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.topUp(new TopUpCommand(InMemoryWalletStore.SYSTEM_WALLET_ID,
                Money.egp("1.00"), TopUpSource.CARD, customer.getId(), GOOD_CARD)))
                .isInstanceOf(DomainException.class);
    }

    // ---------- FR-3, FR-5, FR-12 hold ----------

    @Test
    void holdMovesMoneyFromAvailableToHeld() { // US-3
        topUpByCard(customerWallet, "500.00");

        HoldResult result = hold("PL-1001", "352.50");

        assertThat(result.placed()).isTrue();
        assertThat(result.availableAfter()).isEqualTo(Money.egp("147.50"));
        BalanceView balance = service.getBalance(customerWallet.id());
        assertThat(balance.available()).isEqualTo(Money.egp("147.50"));
        assertThat(balance.held()).isEqualTo(Money.egp("352.50"));
        assertThat(balance.total()).isEqualTo(Money.egp("500.00"));
        assertThat(store.wallets.lockCount).as("the wallet row is locked before the balance is read").isEqualTo(1);
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.HOLD_PLACED);
    }

    @Test
    void holdAddsANewEntryAndNeverChangesTheOldOne() { // US-5
        topUpByCard(customerWallet, "100.00");
        LedgerEntry first = store.ledger.of(customerWallet.id()).get(0);

        hold("PL-1", "40.00");

        List<LedgerEntry> entries = store.ledger.of(customerWallet.id());
        assertThat(entries).hasSize(2);
        assertThat(entries.get(0)).isEqualTo(first);
        assertThat(entries.get(1).type()).isEqualTo(LedgerEntryType.HOLD);
        assertThat(entries.get(1).amount()).isEqualTo(Money.egp("-40.00"));
        assertThat(service.getBalance(customerWallet.id()).available()).isEqualTo(Money.egp("60.00"));
    }

    @Test
    void holdAboveTheAvailableBalanceIsRefusedAndMovesNothing() { // US-17 criterion 3
        topUpByCard(agentWallet, "200.00");

        HoldResult result = hold(agentWallet, "PL-2", "352.50");

        assertThat(result.placed()).isFalse();
        assertThat(result.rejectionReason()).contains("Insufficient funds");
        assertThat(service.getBalance(agentWallet.id()).available()).isEqualTo(Money.egp("200.00"));
        assertThat(store.ledger.of(agentWallet.id())).hasSize(1);
    }

    @Test
    void secondHoldThatWouldGoNegativeIsRefused() { // hard case 4, sequential part
        topUpByCard(customerWallet, "400.00");

        HoldResult first = hold("PL-A", "352.50");
        HoldResult second = hold("PL-B", "352.50");

        assertThat(first.placed()).isTrue();
        assertThat(second.placed()).isFalse();
        assertThat(service.getBalance(customerWallet.id()).available()).isEqualTo(Money.egp("47.50"));
    }

    @Test
    void retryOfTheSameHoldDoesNotChargeTwice() { // hard case 1 safety net
        topUpByCard(customerWallet, "1000.00");

        HoldResult first = hold("PL-K1", "352.50");
        HoldResult again = hold("PL-K1", "352.50");

        assertThat(again.holdId()).isEqualTo(first.holdId());
        assertThat(service.getBalance(customerWallet.id()).available()).isEqualTo(Money.egp("647.50"));
        assertThatThrownBy(() -> hold("PL-K1", "10.00")).isInstanceOf(DomainException.class);
    }

    // ---------- capture and release ----------

    @Test
    void captureMakesTheHoldTheFinalChargeAndCreditsTheFee() { // US-9
        topUpByCard(customerWallet, "1000.00");
        HoldResult hold = hold("PL-9", "352.50");

        service.capture(new CaptureHoldCommand(hold.holdId(), "PL-9", Money.egp("2.50"), customer.getId()));

        BalanceView balance = service.getBalance(customerWallet.id());
        assertThat(balance.available()).isEqualTo(Money.egp("647.50"));
        assertThat(balance.held()).isEqualTo(Money.ZERO);
        assertThat(service.getBalance(InMemoryWalletStore.SYSTEM_WALLET_ID).available())
                .isEqualTo(Money.egp("2.50"));
        assertThat(store.audit.records).extracting(r -> r.action())
                .contains(AuditAction.HOLD_CAPTURED, AuditAction.FEE_INCOME);
    }

    @Test
    void captureWithZeroFeeWritesNoFeeEntry() { // promotion
        topUpByCard(customerWallet, "100.00");
        HoldResult hold = hold("PL-P", "50.00");

        service.capture(new CaptureHoldCommand(hold.holdId(), "PL-P", Money.ZERO, null));

        assertThat(store.ledger.of(InMemoryWalletStore.SYSTEM_WALLET_ID)).isEmpty();
        assertThat(store.audit.last().actorRole()).isEqualTo("SYSTEM");
    }

    @Test
    void releaseReturnsTheMoney() { // US-12 criterion 2
        topUpByCard(customerWallet, "1000.00");
        HoldResult hold = hold("PL-F", "352.50");

        service.release(new ReleaseHoldCommand(hold.holdId(), "PL-F", "AquaCo refused: E42", null));

        BalanceView balance = service.getBalance(customerWallet.id());
        assertThat(balance.available()).isEqualTo(Money.egp("1000.00"));
        assertThat(balance.held()).isEqualTo(Money.ZERO);
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.HOLD_RELEASED);
        assertThat(store.audit.last().reason()).isEqualTo("AquaCo refused: E42");
    }

    @Test
    void aHoldEndsOnlyOnce() {
        topUpByCard(customerWallet, "100.00");
        HoldResult hold = hold("PL-X", "10.00");
        service.capture(new CaptureHoldCommand(hold.holdId(), "PL-X", Money.ZERO, null));

        assertThatThrownBy(() -> service.release(new ReleaseHoldCommand(hold.holdId(), "PL-X", "late", null)))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.capture(new CaptureHoldCommand(hold.holdId(), "PL-OTHER", Money.ZERO,
                null))).isInstanceOf(DomainException.class);
    }

    @Test
    void feeCannotBeMoreThanTheHold() {
        topUpByCard(customerWallet, "100.00");
        HoldResult hold = hold("PL-Y", "10.00");

        assertThatThrownBy(() -> service.capture(new CaptureHoldCommand(hold.holdId(), "PL-Y",
                Money.egp("10.01"), null))).isInstanceOf(DomainException.class);
    }

    // ---------- FR-17 commission ----------

    @Test
    void agentPaysAndEarnsFortyPercentOfTheFee() { // US-17 criterion 1
        topUpByCard(agentWallet, "1000.00");
        HoldResult hold = hold(agentWallet, "PL-AG", "352.50");
        service.capture(new CaptureHoldCommand(hold.holdId(), "PL-AG", Money.egp("2.50"), agent.getId()));

        service.payCommission(new PayCommissionCommand(agentWallet.id(), "PL-AG", Money.egp("1.00"),
                agent.getId()));

        assertThat(service.getBalance(agentWallet.id()).available()).isEqualTo(Money.egp("648.50"));
        assertThat(service.getBalance(InMemoryWalletStore.SYSTEM_WALLET_ID).available())
                .isEqualTo(Money.egp("1.50"));
        assertThat(store.audit.last().action()).isEqualTo(AuditAction.COMMISSION_PAID);
    }

    @Test
    void commissionIsPaidOnceAndOnlyToAgents() {
        service.payCommission(new PayCommissionCommand(agentWallet.id(), "PL-C", Money.egp("1.00"), null));

        assertThatThrownBy(() -> service.payCommission(
                new PayCommissionCommand(agentWallet.id(), "PL-C", Money.egp("1.00"), null)))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.payCommission(
                new PayCommissionCommand(customerWallet.id(), "PL-D", Money.egp("1.00"), null)))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void zeroCommissionMovesNothing() {
        service.payCommission(new PayCommissionCommand(agentWallet.id(), "PL-Z", Money.ZERO, null));

        assertThat(store.ledger.entries).isEmpty();
    }

    // ---------- FR-3 history ----------

    @Test
    void historyIsNewestFirst() { // US-3 criterion 2
        topUpByCard(customerWallet, "100.00");
        clock.advance(Duration.ofMinutes(1));
        topUpByCard(customerWallet, "200.00");
        clock.advance(Duration.ofMinutes(1));
        hold("PL-H", "50.00");

        List<LedgerEntryView> history = service.getHistory(customerWallet.id(), 0, 20);

        assertThat(history).extracting(LedgerEntryView::type).containsExactly("HOLD", "TOPUP", "TOPUP");
        assertThat(history.get(0).amount()).isEqualTo(Money.egp("-50.00"));
        assertThatThrownBy(() -> service.getHistory(customerWallet.id(), 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private BalanceView topUpByCard(Wallet wallet, String amount) {
        UUID actor = wallet.ownerUserId();
        return service.topUp(new TopUpCommand(wallet.id(), Money.egp(amount), TopUpSource.CARD, actor, GOOD_CARD));
    }

    private HoldResult hold(String reference, String amount) {
        return hold(customerWallet, reference, amount);
    }

    private HoldResult hold(Wallet wallet, String reference, String amount) {
        return service.hold(new HoldFundsCommand(wallet.id(), reference, Money.egp(amount), wallet.ownerUserId()));
    }
}
