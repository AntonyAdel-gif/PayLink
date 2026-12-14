package com.paylink.wallet.adapter.in.web;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.wallet.port.in.BlockAccountUseCase;
import com.paylink.wallet.port.in.GetAccountUseCase;
import com.paylink.wallet.port.in.RegisterCustomerUseCase;
import com.paylink.wallet.port.in.UpgradeVerificationUseCase;
import com.paylink.wallet.port.in.dto.AccountView;
import com.paylink.wallet.port.in.dto.RegisterCustomerCommand;

/** Accounts: register (FR-1), read, verify (FR-2), block and unblock (FR-21). */
@RestController
@RequestMapping("/api/v1")
class AccountController {

    private final RegisterCustomerUseCase registerCustomer;
    private final GetAccountUseCase getAccount;
    private final UpgradeVerificationUseCase upgradeVerification;
    private final BlockAccountUseCase blockAccount;

    AccountController(RegisterCustomerUseCase registerCustomer, GetAccountUseCase getAccount,
            UpgradeVerificationUseCase upgradeVerification, BlockAccountUseCase blockAccount) {
        this.registerCustomer = registerCustomer;
        this.getAccount = getAccount;
        this.upgradeVerification = upgradeVerification;
        this.blockAccount = blockAccount;
    }

    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    AccountView register(@Valid @RequestBody RegisterCustomerCommand command) {
        return registerCustomer.register(command);
    }

    @GetMapping("/accounts/{userId}")
    AccountView get(@PathVariable UUID userId) {
        return getAccount.getAccount(userId);
    }

    /** Admin only (FR-2). */
    @PostMapping("/accounts/{userId}/verification")
    AccountView upgrade(@PathVariable UUID userId, @RequestHeader(ActorHeader.NAME) UUID actorId) {
        return upgradeVerification.upgradeToVerified(userId, actorId);
    }

    /** Support only (FR-21). Without {@code until} the account stays blocked until support unblocks it. */
    @PostMapping("/accounts/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void block(@PathVariable UUID userId, @RequestHeader(ActorHeader.NAME) UUID actorId,
            @Valid @RequestBody BlockRequest request) {
        blockAccount.block(userId, request.until(), request.reason(), actorId);
    }

    /** Support only (FR-21). */
    @PostMapping("/accounts/{userId}/unblock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unblock(@PathVariable UUID userId, @RequestHeader(ActorHeader.NAME) UUID actorId) {
        blockAccount.unblock(userId, actorId);
    }

    record BlockRequest(Instant until, @NotBlank String reason) {
    }
}
