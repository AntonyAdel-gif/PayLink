package com.paylink.wallet.adapter.in.web;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.common.domain.Money;
import com.paylink.wallet.port.in.GetTransactionHistoryUseCase;
import com.paylink.wallet.port.in.GetWalletBalanceUseCase;
import com.paylink.wallet.port.in.TopUpWalletUseCase;
import com.paylink.wallet.port.in.dto.BalanceView;
import com.paylink.wallet.port.in.dto.LedgerEntryView;
import com.paylink.wallet.port.in.dto.TopUpCommand;
import com.paylink.wallet.port.in.dto.TopUpSource;

/** Wallet: balance and history (FR-3) and top-up (FR-4). */
@RestController
@RequestMapping("/api/v1/wallets/{walletId}")
class WalletController {

    private final GetWalletBalanceUseCase getBalance;
    private final GetTransactionHistoryUseCase getHistory;
    private final TopUpWalletUseCase topUp;

    WalletController(GetWalletBalanceUseCase getBalance, GetTransactionHistoryUseCase getHistory,
            TopUpWalletUseCase topUp) {
        this.getBalance = getBalance;
        this.getHistory = getHistory;
        this.topUp = topUp;
    }

    @GetMapping("/balance")
    BalanceView balance(@PathVariable UUID walletId) {
        return getBalance.getBalance(walletId);
    }

    @GetMapping("/transactions")
    List<LedgerEntryView> transactions(@PathVariable UUID walletId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return getHistory.getHistory(walletId, page, size);
    }

    /** The customer tops up by card, or an agent submits cash ({@code X-User-Id} is the agent). */
    @PostMapping("/top-ups")
    BalanceView topUp(@PathVariable UUID walletId, @RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody TopUpRequest request) {
        return topUp.topUp(new TopUpCommand(walletId, Money.egp(request.amount()), request.source(), actorId,
                request.cardNumber()));
    }

    /** {@code cardNumber} is needed for CARD only and is never stored. */
    record TopUpRequest(@NotNull @Positive BigDecimal amount, @NotNull TopUpSource source, String cardNumber) {

        @Override
        public String toString() {
            return "TopUpRequest[amount=" + amount + ", source=" + source + "]";
        }
    }
}
